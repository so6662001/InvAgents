package com.steelai.service.payment;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.exception.BizException;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.service.auth.AuthService;
import com.steelai.service.growth.PaymentEventHandler;
import com.steelai.service.notify.NotifyDispatcher;
import com.steelai.service.notify.NotifyMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PayOrderMapper orderMapper;
    private final PayOrderLogMapper logMapper;
    private final AuditLogMapper auditMapper;
    private final TenantMapper tenantMapper;
    private final AuthService authService;
    private final PaymentEventHandler paymentEventHandler;
    private final NotifyDispatcher notifyDispatcher;

    @Value("${payment.hash-salt:steel_pay_2026_secret}")
    private String hashSalt;

    /**
     * 创建支付订单
     */
    @Transactional
    public PayOrder createOrder(Long tenantId, Long userId, String planType,
                                 String orderType, int periodMonths,
                                 BigDecimal amount, String channel,
                                 String shareCode, String groupCode, String bargainCode,
                                 String discountDesc) {
        PayOrder order = new PayOrder();
        order.setTenantId(tenantId);
        order.setUserId(userId);
        order.setOrderNo(generateOrderNo());
        order.setChannel(channel);
        order.setPlanType(planType);
        order.setOrderType(orderType);
        order.setPeriodMonths(periodMonths);
        order.setAmount(amount);
        order.setStatus("PENDING");
        order.setExpireTime(LocalDateTime.now().plusHours(24));
        order.setShareCode(shareCode);
        order.setGroupCode(groupCode);
        order.setBargainCode(bargainCode);
        order.setDiscountDesc(discountDesc);
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());

        // 哈希链
        PayOrder prev = orderMapper.selectOne(new LambdaQueryWrapper<PayOrder>()
                .orderByDesc(PayOrder::getId).last("LIMIT 1"));
        order.setPrevHash(prev != null ? prev.getRecordHash() : "genesis");
        order.setRecordHash(computeHash(order));

        orderMapper.insert(order);
        writeLog(order, "CREATE", null, "PENDING", null, "system", null);
        writeAudit(tenantId, userId, "PAY_ORDER_CREATE", "ORDER", order.getOrderNo(),
                null, "amount=" + amount + ",plan=" + planType, "NORMAL");

        return order;
    }

    /**
     * 支付回调处理（统一入口）
     */
    @Transactional
    public PayOrder processCallback(String orderNo, String channelOrderNo,
                                     BigDecimal paidAmount, String channel,
                                     String rawCallback, String operatorIp) {
        PayOrder order = orderMapper.selectOne(
                new LambdaQueryWrapper<PayOrder>().eq(PayOrder::getOrderNo, orderNo));
        if (order == null) throw new BizException("订单不存在: " + orderNo);

        // 输入校验
        if (paidAmount == null) {
            throw new BizException("回调金额不能为空");
        }

        // 幂等：已支付不重复处理
        if ("PAID".equals(order.getStatus())) {
            log.info("订单已支付，幂等跳过: {}", orderNo);
            return order;
        }

        // 状态机校验
        if (!"PENDING".equals(order.getStatus())) {
            writeAudit(order.getTenantId(), null, "PAY_ILLEGAL_STATUS", "ORDER", orderNo,
                    "status=" + order.getStatus(), "尝试从" + order.getStatus() + "转为PAID", "HIGH");
            throw new BizException("非法状态转换: " + order.getStatus() + " → PAID");
        }

        // 金额校验
        if (paidAmount.compareTo(order.getAmount()) < 0) {
            writeAudit(order.getTenantId(), null, "PAY_AMOUNT_MISMATCH", "ORDER", orderNo,
                    "expected=" + order.getAmount(), "actual=" + paidAmount, "CRITICAL");
            throw new BizException("支付金额不足: 应付" + order.getAmount() + " 实付" + paidAmount);
        }

        // 渠道流水号去重
        if (channelOrderNo != null) {
            Long dup = orderMapper.selectCount(new LambdaQueryWrapper<PayOrder>()
                    .eq(PayOrder::getChannelOrderNo, channelOrderNo)
                    .eq(PayOrder::getStatus, "PAID"));
            if (dup > 0) {
                log.warn("重复回调，流水号已存在: {}", channelOrderNo);
                return order;
            }
        }

        // 更新订单
        String beforeStatus = order.getStatus();
        order.setStatus("PAID");
        order.setChannelOrderNo(channelOrderNo);
        order.setPaidAmount(paidAmount);
        order.setPaidTime(LocalDateTime.now());
        order.setChannel(channel);

        // 计算版本有效期
        Tenant tenant = tenantMapper.selectById(order.getTenantId());
        if (tenant == null) {
            writeAudit(order.getTenantId(), null, "PAY_TENANT_MISSING", "ORDER", orderNo,
                    null, "tenant不存在,支付异常", "CRITICAL");
            throw new BizException("租户不存在,无法开通");
        }
        LocalDate start = (tenant != null && tenant.getPlanEnd() != null
                && tenant.getPlanEnd().isAfter(LocalDate.now()))
                ? tenant.getPlanEnd().plusDays(1) : LocalDate.now();
        LocalDate end = start.plusMonths(order.getPeriodMonths());
        order.setPlanStart(start);
        order.setPlanEnd(end);

        order.setRecordHash(computeHash(order));
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(order);

        // 写日志
        writeLog(order, "PAY", beforeStatus, "PAID", rawCallback, "callback:" + channel, operatorIp);
        writeAudit(order.getTenantId(), order.getUserId(), "PAY_SUCCESS", "ORDER", orderNo,
                "status=PENDING", "status=PAID,amount=" + paidAmount, "HIGH");

        // === 开通链路 ===
        activatePlan(order, tenant, end);

        return order;
    }

    /**
     * 管理员手动确认到账
     */
    @Transactional
    public PayOrder adminConfirm(String orderNo, BigDecimal paidAmount,
                                  String channelOrderNo, String operatorIp) {
        SysUser admin = authService.getCurrentUser();
        if (admin == null) throw new BizException(401, "未登录");

        writeAudit(admin.getTenantId(), admin.getId(), "PAY_ADMIN_CONFIRM", "ORDER", orderNo,
                null, "manual_confirm by " + admin.getUsername(), "HIGH");

        return processCallback(orderNo, channelOrderNo, paidAmount, "ADMIN_CONFIRM", null, operatorIp);
    }

    /**
     * 开通版本功能
     */
    private void activatePlan(PayOrder order, Tenant tenant, LocalDate planEnd) {
        if (tenant == null) return;

        // 更新租户版本
        tenant.setPlanType(order.getPlanType());
        tenant.setPlanStart(order.getPlanStart());
        tenant.setPlanEnd(planEnd);
        tenant.setMaxUsers(getMaxUsers(order.getPlanType()));
        tenant.setUpdateTime(LocalDateTime.now());
        tenantMapper.updateById(tenant);

        log.info("版本开通: tenant={}, plan={}, end={}", tenant.getId(), order.getPlanType(), planEnd);

        // 通知用户
        String planLabel = switch (order.getPlanType()) {
            case "BASIC" -> "基础版";
            case "PRO" -> "专业版";
            case "ENTERPRISE" -> "企业版";
            default -> order.getPlanType();
        };
        notifyDispatcher.dispatch(NotifyMessage.builder()
                .tenantId(order.getTenantId())
                .userId(order.getUserId())
                .title("版本开通成功")
                .content("恭喜！您的" + planLabel + "已开通，有效期至" + planEnd + "。")
                .msgType("SYSTEM")
                .build());

        // 裂变利益分配
        try {
            paymentEventHandler.onPayment(order.getUserId(), order.getTenantId(), order.getPaidAmount());
        } catch (Exception e) {
            log.warn("裂变利益分配异常: {}", e.getMessage());
        }
    }

    /**
     * 查询订单
     */
    public PayOrder getByOrderNo(String orderNo) {
        return orderMapper.selectOne(
                new LambdaQueryWrapper<PayOrder>().eq(PayOrder::getOrderNo, orderNo));
    }

    public List<PayOrder> listByTenant(Long tenantId) {
        return orderMapper.selectList(
                new LambdaQueryWrapper<PayOrder>()
                        .eq(PayOrder::getTenantId, tenantId)
                        .orderByDesc(PayOrder::getCreateTime));
    }

    public List<PayOrder> listPending() {
        return orderMapper.selectList(
                new LambdaQueryWrapper<PayOrder>()
                        .eq(PayOrder::getStatus, "PENDING")
                        .orderByDesc(PayOrder::getCreateTime));
    }

    /**
     * 哈希链巡检
     */
    public List<String> verifyHashChain(int limit) {
        List<PayOrder> orders = orderMapper.selectList(
                new LambdaQueryWrapper<PayOrder>()
                        .orderByDesc(PayOrder::getId)
                        .last("LIMIT " + limit));
        List<String> errors = new ArrayList<>();
        for (PayOrder order : orders) {
            String expected = computeHash(order);
            if (!expected.equals(order.getRecordHash())) {
                errors.add("哈希不匹配: orderNo=" + order.getOrderNo()
                        + " expected=" + expected + " actual=" + order.getRecordHash());
            }
        }
        if (!errors.isEmpty()) {
            writeAudit(0L, 0L, "HASH_CHAIN_BROKEN", "ORDER", "batch",
                    null, String.join("; ", errors), "CRITICAL");
        }
        return errors;
    }

    // ===== helpers =====

    private int getMaxUsers(String planType) {
        return switch (planType) {
            case "BASIC" -> 3;
            case "PRO" -> 10;
            case "ENTERPRISE" -> 999;
            default -> 1;
        };
    }

    private String computeHash(PayOrder o) {
        String raw = o.getOrderNo() + "|" + o.getTenantId() + "|" + o.getPlanType()
                + "|" + o.getAmount() + "|" + o.getStatus() + "|" + o.getPaidTime()
                + "|" + (o.getPrevHash() != null ? o.getPrevHash() : "")
                + "|" + hashSalt;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            return "error";
        }
    }

    private String generateOrderNo() {
        return "PAY" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%04d", new Random().nextInt(10000));
    }

    private void writeLog(PayOrder order, String action, String beforeStatus, String afterStatus,
                           String rawCallback, String operator, String ip) {
        PayOrderLog l = new PayOrderLog();
        l.setOrderId(order.getId());
        l.setOrderNo(order.getOrderNo());
        l.setAction(action);
        l.setBeforeStatus(beforeStatus);
        l.setAfterStatus(afterStatus);
        l.setAmount(order.getAmount());
        l.setChannel(order.getChannel());
        l.setChannelOrderNo(order.getChannelOrderNo());
        l.setOperator(operator);
        l.setOperatorIp(ip);
        l.setRawCallback(rawCallback);
        l.setRecordHash(order.getRecordHash());
        l.setCreateTime(LocalDateTime.now());
        logMapper.insert(l);
    }

    private void writeAudit(Long tenantId, Long userId, String action,
                             String targetType, String targetId,
                             String before, String after, String riskLevel) {
        AuditLog a = new AuditLog();
        a.setTenantId(tenantId);
        a.setUserId(userId);
        a.setAction(action);
        a.setTargetType(targetType);
        a.setTargetId(targetId);
        a.setBeforeValue(before);
        a.setAfterValue(after);
        a.setRiskLevel(riskLevel);
        a.setCreateTime(LocalDateTime.now());
        auditMapper.insert(a);
    }
}
