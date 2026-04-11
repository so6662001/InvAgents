package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.MarketPriceInputDTO;
import com.steelai.domain.entity.MarketPrice;
import com.steelai.domain.mapper.MarketPriceMapper;
import com.steelai.domain.vo.ReplenishPreviewVO.CategoryTrend;
import com.steelai.service.market.MarketPriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Tag(name = "市场行情")
@RestController
@RequestMapping("/api/market")
@RequiredArgsConstructor
public class MarketPriceController {

    private final MarketPriceService marketPriceService;
    private final MarketPriceMapper marketPriceMapper;

    @Operation(summary = "录入市场报价（单条）")
    @PostMapping("/price")
    public R<Void> addPrice(@RequestBody MarketPriceInputDTO dto) {
        marketPriceService.addPrice(dto);
        return R.ok();
    }

    @Operation(summary = "批量录入市场报价")
    @PostMapping("/price/batch")
    public R<Integer> addPriceBatch(@RequestBody List<MarketPriceInputDTO> dtos) {
        int count = 0;
        for (MarketPriceInputDTO dto : dtos) {
            marketPriceService.addPrice(dto);
            count++;
        }
        return R.ok(count);
    }

    @Operation(summary = "报价列表（分页）")
    @GetMapping("/price/list")
    public R<IPage<MarketPrice>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        Long tenantId = TenantContext.getTenantId();
        LambdaQueryWrapper<MarketPrice> q = new LambdaQueryWrapper<MarketPrice>()
                .and(w -> w.eq(MarketPrice::getTenantId, tenantId).or().eq(MarketPrice::getTenantId, 0L))
                .orderByDesc(MarketPrice::getPriceDate);
        if (category != null) q.eq(MarketPrice::getCategory, category);
        if (startDate != null) q.ge(MarketPrice::getPriceDate, LocalDate.parse(startDate));
        if (endDate != null) q.le(MarketPrice::getPriceDate, LocalDate.parse(endDate));
        return R.ok(marketPriceMapper.selectPage(new Page<>(page, size), q));
    }

    @Operation(summary = "删除报价")
    @DeleteMapping("/price/{id}")
    public R<Void> deletePrice(@PathVariable Long id) {
        marketPriceMapper.deleteById(id);
        return R.ok();
    }

    @Operation(summary = "获取分品类行情趋势")
    @GetMapping("/trends")
    public R<List<CategoryTrend>> trends(
            @RequestParam(defaultValue = "螺纹钢,线材,热轧卷板,冷轧卷板,中厚板,型钢") String categories) {
        return R.ok(marketPriceService.getCategoryTrends(Arrays.asList(categories.split(","))));
    }
}
