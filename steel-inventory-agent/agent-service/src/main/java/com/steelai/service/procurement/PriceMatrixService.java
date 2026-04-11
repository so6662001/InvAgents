package com.steelai.service.procurement;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PriceMatrixService {

    private final PriceMatrixTemplateMapper templateMapper;
    private final PriceMatrixRowMapper rowMapper;
    private final SupplierPriceMapper priceMapper;
    private final SupplierMapper supplierMapper;
    private final SupplierInventoryMapper invMapper;

    /**
     * 生成价格矩阵数据
     */
    public MatrixData getMatrix(Long templateId) {
        Long tenantId = TenantContext.getTenantId();
        PriceMatrixTemplate tpl = templateMapper.selectById(templateId);
        if (tpl == null) return MatrixData.empty();

        // 行定义
        List<PriceMatrixRow> rows = rowMapper.selectList(
                new LambdaQueryWrapper<PriceMatrixRow>()
                        .eq(PriceMatrixRow::getTemplateId, templateId)
                        .orderByAsc(PriceMatrixRow::getRowOrder));

        // 列（供应商）
        List<Long> supplierIds = new ArrayList<>();
        if (tpl.getSupplierIds() != null && !tpl.getSupplierIds().isEmpty()) {
            for (String s : tpl.getSupplierIds().split(",")) {
                try { supplierIds.add(Long.parseLong(s.trim())); } catch (Exception ignored) {}
            }
        }
        List<Supplier> suppliers = supplierIds.isEmpty() ? Collections.emptyList() :
                supplierMapper.selectList(
                        new LambdaQueryWrapper<Supplier>().in(Supplier::getId, supplierIds));
        Map<Long, String> supplierNames = suppliers.stream()
                .collect(Collectors.toMap(Supplier::getId, Supplier::getSupplierName));

        // 报价
        List<SupplierPrice> prices = priceMapper.selectList(
                new LambdaQueryWrapper<SupplierPrice>()
                        .eq(SupplierPrice::getTenantId, tenantId)
                        .eq(tpl.getCategory() != null, SupplierPrice::getCategory, tpl.getCategory())
                        .in(!supplierIds.isEmpty(), SupplierPrice::getSupplierId, supplierIds));

        // 构建矩阵
        List<MatrixRow> matrixRows = new ArrayList<>();
        for (PriceMatrixRow row : rows) {
            Map<Long, BigDecimal> priceBySupplier = new LinkedHashMap<>();
            Map<Long, BigDecimal> qtyBySupplier = new LinkedHashMap<>();

            for (Long sid : supplierIds) {
                BigDecimal matchedPrice = findMatchingPrice(prices, sid, row, tpl);
                priceBySupplier.put(sid, matchedPrice);

                // 库存
                List<SupplierInventory> invs = invMapper.selectList(
                        new LambdaQueryWrapper<SupplierInventory>()
                                .eq(SupplierInventory::getTenantId, tenantId)
                                .eq(SupplierInventory::getSupplierId, sid)
                                .like(row.getSpecPattern() != null,
                                        SupplierInventory::getSpec, row.getSpecPattern()));
                BigDecimal totalQty = invs.stream()
                        .map(i -> i.getAvailableQty() != null ? i.getAvailableQty() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                qtyBySupplier.put(sid, totalQty);
            }

            matrixRows.add(MatrixRow.builder()
                    .specPattern(row.getSpecPattern())
                    .subLabel(row.getSubLabel())
                    .prices(priceBySupplier)
                    .quantities(qtyBySupplier)
                    .build());
        }

        return MatrixData.builder()
                .templateId(templateId)
                .templateName(tpl.getTemplateName())
                .category(tpl.getCategory())
                .supplierIds(supplierIds)
                .supplierNames(supplierNames)
                .rows(matrixRows)
                .build();
    }

    /**
     * 快速查价：输入规格关键字，返回所有供应商的价格+库存
     */
    public List<QuickPriceResult> quickSearch(String keyword) {
        Long tenantId = TenantContext.getTenantId();

        List<SupplierPrice> prices = priceMapper.selectList(
                new LambdaQueryWrapper<SupplierPrice>()
                        .eq(SupplierPrice::getTenantId, tenantId)
                        .and(w -> w.like(SupplierPrice::getSpec, keyword)
                                .or().like(SupplierPrice::getCategory, keyword)));

        Map<Long, Supplier> sm = supplierMapper.selectList(
                new LambdaQueryWrapper<Supplier>()
                        .eq(Supplier::getTenantId, tenantId)
                        .eq(Supplier::getEnabled, 1))
                .stream().collect(Collectors.toMap(Supplier::getId, s -> s));

        List<QuickPriceResult> results = new ArrayList<>();
        for (SupplierPrice sp : prices) {
            Supplier supplier = sm.get(sp.getSupplierId());
            if (supplier == null) continue;

            List<SupplierInventory> invs = invMapper.selectList(
                    new LambdaQueryWrapper<SupplierInventory>()
                            .eq(SupplierInventory::getTenantId, tenantId)
                            .eq(SupplierInventory::getSupplierId, sp.getSupplierId())
                            .eq(sp.getProductId() != null, SupplierInventory::getProductId, sp.getProductId()));
            BigDecimal availQty = invs.stream()
                    .map(i -> i.getAvailableQty() != null ? i.getAvailableQty() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            results.add(QuickPriceResult.builder()
                    .supplierId(sp.getSupplierId())
                    .supplierName(supplier.getSupplierName())
                    .category(sp.getCategory())
                    .spec(sp.getSpec())
                    .material(sp.getMaterial())
                    .basePrice(sp.getBasePrice())
                    .acceptancePrice(sp.getAcceptancePrice())
                    .creditPrice(sp.getCreditPrice())
                    .processingFee(sp.getProcessingFee())
                    .availableQty(availQty)
                    .settlement(supplier.getDefaultSettlement())
                    .build());
        }

        results.sort(Comparator.comparing(r -> r.getBasePrice() != null
                ? r.getBasePrice() : BigDecimal.valueOf(99999)));

        return results;
    }

    @Transactional
    public Long createTemplate(PriceMatrixTemplate tpl, List<PriceMatrixRow> rows) {
        tpl.setTenantId(TenantContext.getTenantId());
        templateMapper.insert(tpl);
        if (rows != null) {
            for (int i = 0; i < rows.size(); i++) {
                rows.get(i).setTemplateId(tpl.getId());
                rows.get(i).setRowOrder(i);
                rowMapper.insert(rows.get(i));
            }
        }
        return tpl.getId();
    }

    public List<PriceMatrixTemplate> listTemplates() {
        return templateMapper.selectList(
                new LambdaQueryWrapper<PriceMatrixTemplate>()
                        .eq(PriceMatrixTemplate::getTenantId, TenantContext.getTenantId()));
    }

    private BigDecimal findMatchingPrice(List<SupplierPrice> prices, Long supplierId,
                                          PriceMatrixRow row, PriceMatrixTemplate tpl) {
        for (SupplierPrice sp : prices) {
            if (!Objects.equals(sp.getSupplierId(), supplierId)) continue;

            boolean specMatch = row.getSpecPattern() == null
                    || (sp.getSpec() != null && sp.getSpec().contains(row.getSpecPattern()));

            boolean subMatch = true;
            if ("WALL_THICKNESS".equals(tpl.getSubDimension()) && row.getSubMin() != null) {
                BigDecimal wt = sp.getWallThickness();
                if (wt != null) {
                    subMatch = wt.compareTo(row.getSubMin()) >= 0
                            && (row.getSubMax() == null || wt.compareTo(row.getSubMax()) <= 0);
                }
            } else if ("TOLERANCE".equals(tpl.getSubDimension()) && row.getSubMin() != null) {
                BigDecimal tol = sp.getTolerance();
                if (tol != null) {
                    subMatch = tol.compareTo(row.getSubMin()) >= 0
                            && (row.getSubMax() == null || tol.compareTo(row.getSubMax()) <= 0);
                }
            }

            if (specMatch && subMatch) {
                return sp.getBasePrice();
            }
        }
        return null;
    }

    @lombok.Data @lombok.Builder
    public static class MatrixData {
        private Long templateId;
        private String templateName;
        private String category;
        private List<Long> supplierIds;
        private Map<Long, String> supplierNames;
        private List<MatrixRow> rows;
        public static MatrixData empty() {
            return MatrixData.builder().rows(Collections.emptyList())
                    .supplierIds(Collections.emptyList())
                    .supplierNames(Collections.emptyMap()).build();
        }
    }

    @lombok.Data @lombok.Builder
    public static class MatrixRow {
        private String specPattern;
        private String subLabel;
        private Map<Long, BigDecimal> prices;
        private Map<Long, BigDecimal> quantities;
    }

    @lombok.Data @lombok.Builder
    public static class QuickPriceResult {
        private Long supplierId;
        private String supplierName;
        private String category;
        private String spec;
        private String material;
        private BigDecimal basePrice;
        private BigDecimal acceptancePrice;
        private BigDecimal creditPrice;
        private BigDecimal processingFee;
        private BigDecimal availableQty;
        private String settlement;
    }
}
