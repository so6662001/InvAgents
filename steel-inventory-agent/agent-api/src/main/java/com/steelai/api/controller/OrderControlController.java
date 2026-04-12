package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.InventoryStock;
import com.steelai.domain.entity.RegionalPrice;
import com.steelai.domain.mapper.InventoryStockMapper;
import com.steelai.domain.mapper.RegionalPriceMapper;
import com.steelai.domain.mapper.ProductMapper;
import com.steelai.domain.entity.Product;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * 开单管控接口
 * ERP系统在创建销售出库单时调用此接口，校验是否低于成本价
 */
@Tag(name = "开单管控")
@RestController
@RequestMapping("/api/order-control")
@RequiredArgsConstructor
public class OrderControlController {

    private final InventoryStockMapper stockMapper;
    private final ProductMapper productMapper;
    private final RegionalPriceMapper regionalPriceMapper;

    @Operation(summary = "开单校验（ERP调用）：检查销售价是否低于成本价")
    @PostMapping("/check")
    public R<CheckResult> check(@RequestBody CheckRequest req) {
        if (req.getProductCode() == null || req.getProductCode().isEmpty()) {
            return R.fail(400, "商品编码不能为空");
        }
        if (req.getSellPrice() == null) {
            return R.fail(400, "销售单价不能为空");
        }
        Long tenantId = TenantContext.getTenantId();

        Product product = productMapper.selectOne(
                new LambdaQueryWrapper<Product>()
                        .eq(Product::getTenantId, tenantId)
                        .eq(Product::getProductCode, req.getProductCode()));
        if (product == null) {
            return R.ok(CheckResult.pass("商品未在系统中找到，跳过校验"));
        }

        // 查成本价（取最新批次）
        InventoryStock stock = stockMapper.selectOne(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .eq(InventoryStock::getProductId, product.getId())
                        .gt(InventoryStock::getQuantity, 0)
                        .isNotNull(InventoryStock::getCostPrice)
                        .orderByDesc(InventoryStock::getInboundDate)
                        .last("LIMIT 1"));

        if (stock == null || stock.getCostPrice() == null) {
            return R.ok(CheckResult.pass("无库存成本数据，跳过校验"));
        }

        BigDecimal costPrice = stock.getCostPrice();
        BigDecimal sellPrice = req.getSellPrice();
        BigDecimal diff = sellPrice.subtract(costPrice);

        // 查区域成交价作为参考
        BigDecimal marketPrice = null;
        List<RegionalPrice> rps = regionalPriceMapper.selectByDate(tenantId, LocalDate.now());
        for (RegionalPrice rp : rps) {
            if (product.getCategory() != null && product.getCategory().equals(rp.getCategory())) {
                marketPrice = rp.getAvgPrice();
                break;
            }
        }

        CheckResult result = new CheckResult();
        result.setProductCode(req.getProductCode());
        result.setProductName(product.getProductName());
        result.setCostPrice(costPrice);
        result.setSellPrice(sellPrice);
        result.setMarketPrice(marketPrice);
        result.setDiff(diff);

        if (diff.compareTo(BigDecimal.ZERO) < 0) {
            result.setAllowed(false);
            result.setLevel("BLOCK");
            result.setMessage(String.format("⚠ 销售价%.2f低于成本价%.2f，亏损%.2f元/吨。建议调高售价或申请特批。",
                    sellPrice, costPrice, diff.abs()));
            result.setCanOverride(true);
        } else if (diff.compareTo(BigDecimal.valueOf(20)) < 0) {
            result.setAllowed(true);
            result.setLevel("WARN");
            result.setMessage(String.format("提示：利润仅%.2f元/吨，利润偏低。", diff));
            result.setCanOverride(true);
        } else {
            result.setAllowed(true);
            result.setLevel("PASS");
            result.setMessage("校验通过");
            result.setCanOverride(true);
        }

        return R.ok(result);
    }

    @Operation(summary = "批量开单校验")
    @PostMapping("/check-batch")
    public R<List<CheckResult>> checkBatch(@RequestBody List<CheckRequest> reqs) {
        List<CheckResult> results = new ArrayList<>();
        for (CheckRequest req : reqs) {
            results.add(check(req).getData());
        }
        return R.ok(results);
    }

    @Data
    public static class CheckRequest {
        private String productCode;
        private BigDecimal sellPrice;
        private BigDecimal quantity;
    }

    @Data
    public static class CheckResult {
        private String productCode;
        private String productName;
        private BigDecimal costPrice;
        private BigDecimal sellPrice;
        private BigDecimal marketPrice;
        private BigDecimal diff;
        private boolean allowed;
        private String level;
        private String message;
        private boolean canOverride;

        static CheckResult pass(String msg) {
            CheckResult r = new CheckResult();
            r.setAllowed(true);
            r.setLevel("PASS");
            r.setMessage(msg);
            r.setCanOverride(true);
            return r;
        }
    }
}
