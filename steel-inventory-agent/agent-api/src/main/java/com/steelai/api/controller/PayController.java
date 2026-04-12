package com.steelai.api.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.PayOrder;
import com.steelai.service.auth.AuthService;
import com.steelai.domain.entity.SysUser;
import com.steelai.service.payment.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Tag(name = "支付管理")
@RestController
@RequestMapping("/api/pay")
@RequiredArgsConstructor
public class PayController {

    private final PaymentService paymentService;
    private final AuthService authService;

    @Operation(summary = "创建支付订单")
    @PostMapping("/create")
    public R<PayOrder> create(@RequestBody CreateOrderDTO dto) {
        StpUtil.checkLogin();
        SysUser user = authService.getCurrentUser();
        if (user == null) return R.fail(401, "未登录");
        Long tenantId = user.getTenantId();
        Long userId = user.getId();
        PayOrder order = paymentService.createOrder(tenantId, userId,
                dto.getPlanType(), dto.getOrderType(), dto.getPeriodMonths(),
                dto.getAmount(), dto.getChannel(),
                dto.getShareCode(), dto.getGroupCode(), dto.getBargainCode(),
                dto.getDiscountDesc());
        return R.ok(order);
    }

    @Operation(summary = "查询支付状态（前端轮询）")
    @GetMapping("/status/{orderNo}")
    public R<Map<String, Object>> status(@PathVariable String orderNo) {
        StpUtil.checkLogin();
        PayOrder order = paymentService.getByOrderNo(orderNo);
        if (order == null) return R.fail("订单不存在");
        SysUser user = authService.getCurrentUser();
        if (user != null && !order.getTenantId().equals(user.getTenantId())) {
            return R.fail(403, "无权查看此订单");
        }
        return R.ok(Map.of("orderNo", orderNo, "status", order.getStatus(),
                "paidTime", order.getPaidTime() != null ? order.getPaidTime().toString() : ""));
    }

    @Operation(summary = "微信支付回调")
    @PostMapping("/callback/wechat")
    public R<Void> wechatCallback(@RequestBody String body, HttpServletRequest request) {
        // TODO: 微信验签后提取orderNo/channelOrderNo/amount
        // 这里是框架预留，实际对接时补充验签逻辑
        return R.ok();
    }

    @Operation(summary = "支付宝回调")
    @PostMapping("/callback/alipay")
    public R<Void> alipayCallback(@RequestBody String body, HttpServletRequest request) {
        // TODO: 支付宝验签后提取参数
        return R.ok();
    }

    @Operation(summary = "南京银行银企直联回调")
    @PostMapping("/callback/njbank")
    public R<Void> njbankCallback(@RequestBody String body, HttpServletRequest request) {
        // TODO: 银行IP白名单+证书验签
        return R.ok();
    }

    @Operation(summary = "管理员手动确认到账")
    @PostMapping("/admin/confirm")
    @RequirePermission("tenant:edit")
    public R<PayOrder> adminConfirm(@RequestParam String orderNo,
                                     @RequestParam BigDecimal paidAmount,
                                     @RequestParam(required = false) String channelOrderNo,
                                     HttpServletRequest request) {
        return R.ok(paymentService.adminConfirm(orderNo, paidAmount, channelOrderNo, getIp(request)));
    }

    @Operation(summary = "支付订单列表（管理后台）")
    @GetMapping("/admin/list")
    @RequirePermission("tenant:view")
    public R<List<PayOrder>> adminList() {
        return R.ok(paymentService.listPending());
    }

    @Operation(summary = "我的订单")
    @GetMapping("/my-orders")
    public R<List<PayOrder>> myOrders() {
        StpUtil.checkLogin();
        SysUser user = authService.getCurrentUser();
        if (user == null) return R.fail(401, "未登录");
        Long tenantId = user.getTenantId();
        return R.ok(paymentService.listByTenant(tenantId));
    }

    @Operation(summary = "哈希链巡检")
    @GetMapping("/admin/verify-hash")
    @RequirePermission("tenant:view")
    public R<List<String>> verifyHash(@RequestParam(defaultValue = "100") int limit) {
        return R.ok(paymentService.verifyHashChain(limit));
    }

    private String getIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        return ip != null ? ip : request.getRemoteAddr();
    }

    @Data
    public static class CreateOrderDTO {
        private String planType;
        private String orderType = "NEW";
        private int periodMonths = 12;
        private BigDecimal amount;
        private String channel;
        private String shareCode;
        private String groupCode;
        private String bargainCode;
        private String discountDesc;
    }
}
