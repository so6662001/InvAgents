package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.domain.dto.MarketPriceInputDTO;
import com.steelai.domain.vo.ReplenishPreviewVO.CategoryTrend;
import com.steelai.service.market.MarketPriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@Tag(name = "市场行情")
@RestController
@RequestMapping("/api/market")
@RequiredArgsConstructor
public class MarketPriceController {

    private final MarketPriceService marketPriceService;

    @Operation(summary = "录入市场报价")
    @PostMapping("/price")
    public R<Void> addPrice(@RequestBody MarketPriceInputDTO dto) {
        marketPriceService.addPrice(dto);
        return R.ok();
    }

    @Operation(summary = "获取分品类行情趋势")
    @GetMapping("/trends")
    public R<List<CategoryTrend>> trends(
            @RequestParam(defaultValue = "螺纹钢,线材,热轧卷板,冷轧卷板,中厚板,型钢") String categories) {
        List<String> cats = Arrays.asList(categories.split(","));
        return R.ok(marketPriceService.getCategoryTrends(cats));
    }
}
