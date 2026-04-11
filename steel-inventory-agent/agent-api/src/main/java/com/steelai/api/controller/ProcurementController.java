package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.domain.entity.PriceMatrixRow;
import com.steelai.domain.entity.PriceMatrixTemplate;
import com.steelai.service.procurement.PriceMatrixService;
import com.steelai.service.procurement.ProcurementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "采购配货")
@RestController
@RequestMapping("/api/procurement")
@RequiredArgsConstructor
public class ProcurementController {

    private final ProcurementService procurementService;
    private final PriceMatrixService priceMatrixService;

    @Operation(summary = "从请购单自动比价配货")
    @PostMapping("/plan/{reqId}")
    public R<ProcurementService.ProcurementPlan> generatePlan(@PathVariable Long reqId) {
        return R.ok(procurementService.generatePlan(reqId));
    }

    @Operation(summary = "价格矩阵模板列表")
    @GetMapping("/matrix/templates")
    public R<List<PriceMatrixTemplate>> matrixTemplates() {
        return R.ok(priceMatrixService.listTemplates());
    }

    @Operation(summary = "创建价格矩阵模板")
    @PostMapping("/matrix/template")
    public R<Long> createMatrix(@RequestBody MatrixCreateDTO dto) {
        return R.ok(priceMatrixService.createTemplate(dto.getTemplate(), dto.getRows()));
    }

    @Operation(summary = "获取价格矩阵数据")
    @GetMapping("/matrix/{templateId}")
    public R<PriceMatrixService.MatrixData> getMatrix(@PathVariable Long templateId) {
        return R.ok(priceMatrixService.getMatrix(templateId));
    }

    @Operation(summary = "快速查价")
    @GetMapping("/quick-price")
    public R<List<PriceMatrixService.QuickPriceResult>> quickPrice(@RequestParam String keyword) {
        return R.ok(priceMatrixService.quickSearch(keyword));
    }

    @Data
    public static class MatrixCreateDTO {
        private PriceMatrixTemplate template;
        private List<PriceMatrixRow> rows;
    }
}
