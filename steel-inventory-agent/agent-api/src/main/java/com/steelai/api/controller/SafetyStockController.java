package com.steelai.api.controller;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.domain.dto.SafetyStockCoefficientDTO;
import com.steelai.domain.vo.SafetyStockVO;
import com.steelai.service.safety.SafetyStockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "安全库存管理")
@RestController
@RequestMapping("/api/safety-stock")
@RequiredArgsConstructor
public class SafetyStockController {

    private final SafetyStockService safetyStockService;

    @Operation(summary = "安全库存列表")
    @GetMapping("/list")
    public R<List<SafetyStockVO>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword) {
        return R.ok(safetyStockService.list(category, keyword));
    }

    @Operation(summary = "手动触发安全库存计算")
    @PostMapping("/calculate")
    @RequirePermission("safety:calc")
    public R<Integer> calculate() {
        return R.ok(safetyStockService.calculateAll());
    }

    @Operation(summary = "采购员调整安全库存系数")
    @PostMapping("/coefficient")
    @RequirePermission("safety:edit")
    public R<Void> updateCoefficient(@RequestBody SafetyStockCoefficientDTO dto) {
        safetyStockService.updateCoefficient(dto);
        return R.ok();
    }
}
