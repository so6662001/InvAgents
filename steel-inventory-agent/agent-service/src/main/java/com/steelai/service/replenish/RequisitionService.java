package com.steelai.service.replenish;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.exception.BizException;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.RequisitionCreateDTO;
import com.steelai.domain.dto.RequisitionCreateDTO.RequisitionItemDTO;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.domain.vo.ReplenishItemVO;
import com.steelai.domain.vo.RequisitionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequisitionService {

    private final PurchaseRequisitionMapper reqMapper;
    private final PurchaseRequisitionItemMapper itemMapper;
    private final ProductMapper productMapper;

    @Transactional
    public Long create(RequisitionCreateDTO dto) {
        Long tenantId = TenantContext.getTenantId();

        PurchaseRequisition req = new PurchaseRequisition();
        req.setTenantId(tenantId);
        req.setReqNo(generateReqNo(tenantId));
        req.setReqDate(LocalDate.now());
        req.setBaseMode(dto.getBaseMode());
        req.setReplenishMode(dto.getReplenishMode());
        req.setCoefficient(dto.getCoefficient());
        req.setTargetWeight(dto.getTargetWeight());
        req.setTargetAmount(dto.getTargetAmount());
        req.setAllocStrategy(dto.getAllocStrategy());
        req.setStatus("DRAFT");
        req.setRemark(dto.getRemark());
        req.setCreateTime(LocalDateTime.now());
        req.setUpdateTime(LocalDateTime.now());

        int totalPieces = 0;
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;

        if (dto.getItems() != null) {
            req.setTotalItems(dto.getItems().size());
            for (RequisitionItemDTO itemDto : dto.getItems()) {
                if (itemDto.getPieces() == null || itemDto.getPieces() <= 0) continue;
                totalPieces += itemDto.getPieces();

                Product p = productMapper.selectById(itemDto.getProductId());
                if (p != null && p.getWeightPerBundle() != null) {
                    BigDecimal w = p.getWeightPerBundle().multiply(BigDecimal.valueOf(itemDto.getPieces()));
                    totalWeight = totalWeight.add(w);
                    if (itemDto.getEstPrice() != null) {
                        totalAmount = totalAmount.add(w.multiply(itemDto.getEstPrice()));
                    }
                }
            }
        }

        req.setTotalPieces(totalPieces);
        req.setTotalWeight(totalWeight.setScale(4, RoundingMode.HALF_UP));
        req.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        reqMapper.insert(req);

        if (dto.getItems() != null) {
            for (RequisitionItemDTO itemDto : dto.getItems()) {
                if (itemDto.getPieces() == null || itemDto.getPieces() <= 0) continue;

                Product p = productMapper.selectById(itemDto.getProductId());
                double wpb = p != null && p.getWeightPerBundle() != null ? p.getWeightPerBundle().doubleValue() : 3.0;
                int ppb = p != null && p.getPiecesPerBundle() != null ? p.getPiecesPerBundle() : 1;

                PurchaseRequisitionItem item = new PurchaseRequisitionItem();
                item.setTenantId(tenantId);
                item.setReqId(req.getId());
                item.setProductId(itemDto.getProductId());
                item.setProducer(itemDto.getProducer());
                item.setPieces(itemDto.getPieces());
                item.setQuantity(BigDecimal.valueOf((long) itemDto.getPieces() * ppb));
                item.setWeight(BigDecimal.valueOf(itemDto.getPieces() * wpb).setScale(4, RoundingMode.HALF_UP));
                item.setEstPrice(itemDto.getEstPrice());
                if (itemDto.getEstPrice() != null) {
                    item.setEstAmount(item.getWeight().multiply(itemDto.getEstPrice()).setScale(2, RoundingMode.HALF_UP));
                }
                item.setTransportMode(itemDto.getTransportMode());
                item.setLocked(itemDto.getLocked() != null ? itemDto.getLocked() : 0);
                item.setRemark(itemDto.getRemark());
                item.setCreateTime(LocalDateTime.now());
                itemMapper.insert(item);
            }
        }

        log.info("请购单创建成功: {}, 件数={}, 重量={}", req.getReqNo(), totalPieces, totalWeight);
        return req.getId();
    }

    public List<RequisitionVO> list(String status) {
        Long tenantId = TenantContext.getTenantId();
        LambdaQueryWrapper<PurchaseRequisition> query = new LambdaQueryWrapper<PurchaseRequisition>()
                .eq(PurchaseRequisition::getTenantId, tenantId)
                .orderByDesc(PurchaseRequisition::getCreateTime);
        if (status != null) query.eq(PurchaseRequisition::getStatus, status);

        return reqMapper.selectList(query).stream().map(this::toVO).collect(Collectors.toList());
    }

    public RequisitionVO detail(Long id) {
        PurchaseRequisition req = reqMapper.selectById(id);
        if (req == null) throw new BizException("请购单不存在");

        RequisitionVO vo = toVO(req);
        List<PurchaseRequisitionItem> items = itemMapper.selectByReqId(id);
        List<Long> pids = items.stream().map(PurchaseRequisitionItem::getProductId).collect(Collectors.toList());
        Map<Long, Product> pm = pids.isEmpty() ? Collections.emptyMap() :
                productMapper.selectList(new LambdaQueryWrapper<Product>().in(Product::getId, pids))
                        .stream().collect(Collectors.toMap(Product::getId, p -> p));

        vo.setItems(items.stream().map(item -> {
            Product p = pm.get(item.getProductId());
            ReplenishItemVO iv = new ReplenishItemVO();
            iv.setProductId(item.getProductId());
            iv.setProductCode(p != null ? p.getProductCode() : "");
            iv.setProductName(p != null ? p.getProductName() : "");
            iv.setCategory(p != null ? p.getCategory() : "");
            iv.setSpec(p != null ? p.getSpec() : "");
            iv.setMaterial(p != null ? p.getMaterial() : "");
            iv.setProducer(item.getProducer());
            iv.setCurrentStock(item.getCurrentStock());
            iv.setSafetyStock(item.getSafetyStock());
            iv.setInTransitQty(item.getInTransitQty());
            iv.setGapQty(item.getGapQty());
            iv.setUrgencyLevel(item.getUrgencyLevel());
            iv.setPieces(item.getPieces());
            iv.setQuantity(item.getQuantity());
            iv.setWeight(item.getWeight());
            iv.setEstPrice(item.getEstPrice());
            iv.setEstAmount(item.getEstAmount());
            iv.setTransportMode(item.getTransportMode());
            iv.setTransportBatch(item.getTransportBatch());
            iv.setEstTransitDays(item.getEstTransitDays());
            iv.setLocked(item.getLocked() != null && item.getLocked() == 1);
            return iv;
        }).collect(Collectors.toList()));

        return vo;
    }

    @Transactional
    public void submit(Long id) {
        updateStatus(id, "DRAFT", "PENDING");
    }

    @Transactional
    public void approve(Long id, String auditor) {
        PurchaseRequisition req = reqMapper.selectById(id);
        if (req == null || !"PENDING".equals(req.getStatus())) {
            throw new BizException("请购单状态不允许审核");
        }
        req.setStatus("APPROVED");
        req.setAuditor(auditor);
        req.setAuditTime(LocalDateTime.now());
        req.setUpdateTime(LocalDateTime.now());
        reqMapper.updateById(req);
    }

    @Transactional
    public void reject(Long id, String auditor) {
        PurchaseRequisition req = reqMapper.selectById(id);
        if (req == null || !"PENDING".equals(req.getStatus())) {
            throw new BizException("请购单状态不允许驳回");
        }
        req.setStatus("REJECTED");
        req.setAuditor(auditor);
        req.setAuditTime(LocalDateTime.now());
        req.setUpdateTime(LocalDateTime.now());
        reqMapper.updateById(req);
    }

    private void updateStatus(Long id, String expectedStatus, String newStatus) {
        PurchaseRequisition req = reqMapper.selectById(id);
        if (req == null || !expectedStatus.equals(req.getStatus())) {
            throw new BizException("请购单状态不允许此操作");
        }
        req.setStatus(newStatus);
        req.setUpdateTime(LocalDateTime.now());
        reqMapper.updateById(req);
    }

    private RequisitionVO toVO(PurchaseRequisition req) {
        RequisitionVO vo = new RequisitionVO();
        vo.setId(req.getId());
        vo.setReqNo(req.getReqNo());
        vo.setReqDate(req.getReqDate());
        vo.setBaseMode(req.getBaseMode());
        vo.setReplenishMode(req.getReplenishMode());
        vo.setCoefficient(req.getCoefficient());
        vo.setTargetWeight(req.getTargetWeight());
        vo.setTotalItems(req.getTotalItems());
        vo.setTotalPieces(req.getTotalPieces());
        vo.setTotalWeight(req.getTotalWeight());
        vo.setTotalAmount(req.getTotalAmount());
        vo.setTotalFreight(req.getTotalFreight());
        vo.setStatus(req.getStatus());
        vo.setCreator(req.getCreator());
        vo.setRemark(req.getRemark());
        vo.setCreateTime(req.getCreateTime());
        return vo;
    }

    private String generateReqNo(Long tenantId) {
        String prefix = "PR" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Long count = reqMapper.selectCount(
                new LambdaQueryWrapper<PurchaseRequisition>()
                        .eq(PurchaseRequisition::getTenantId, tenantId)
                        .likeRight(PurchaseRequisition::getReqNo, prefix));
        return prefix + String.format("%04d", count + 1);
    }
}
