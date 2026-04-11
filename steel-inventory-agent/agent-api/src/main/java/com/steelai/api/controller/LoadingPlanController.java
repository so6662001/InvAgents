package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.procurement.LoadingOptimizer;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.LoadingHistory;
import com.steelai.domain.entity.LoadingPlan;
import com.steelai.domain.entity.LoadingPlanItem;
import com.steelai.domain.mapper.LoadingHistoryMapper;
import com.steelai.domain.mapper.LoadingPlanItemMapper;
import com.steelai.domain.mapper.LoadingPlanMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "装车计划管理")
@RestController
@RequestMapping("/api/loading")
@RequiredArgsConstructor
public class LoadingPlanController {

    private final LoadingPlanMapper planMapper;
    private final LoadingPlanItemMapper itemMapper;
    private final LoadingHistoryMapper historyMapper;
    private final LoadingOptimizer loadingOptimizer;

    @Operation(summary = "装车计划列表")
    @GetMapping("/plans")
    public R<List<LoadingPlan>> list(@RequestParam(required = false) String status) {
        Long tid = TenantContext.getTenantId();
        LambdaQueryWrapper<LoadingPlan> q = new LambdaQueryWrapper<LoadingPlan>()
                .eq(LoadingPlan::getTenantId, tid)
                .orderByDesc(LoadingPlan::getCreateTime);
        if (status != null) q.eq(LoadingPlan::getStatus, status);
        return R.ok(planMapper.selectList(q));
    }

    @Operation(summary = "装车计划明细")
    @GetMapping("/plans/{id}/items")
    public R<Map<String, Object>> detail(@PathVariable Long id) {
        LoadingPlan plan = planMapper.selectById(id);
        List<LoadingPlanItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<LoadingPlanItem>()
                        .eq(LoadingPlanItem::getPlanId, id));
        Map<String, Object> result = new HashMap<>();
        result.put("plan", plan);
        result.put("items", items);
        return R.ok(result);
    }

    @Operation(summary = "确认装车计划")
    @PostMapping("/plans/{id}/confirm")
    public R<Void> confirm(@PathVariable Long id) {
        LoadingPlan plan = planMapper.selectById(id);
        if (plan != null) {
            plan.setStatus("CONFIRMED");
            planMapper.updateById(plan);
        }
        return R.ok();
    }

    @Operation(summary = "完成装车并提交反馈")
    @PostMapping("/plans/{id}/feedback")
    public R<Void> feedback(@PathVariable Long id, @RequestBody FeedbackDTO dto) {
        LoadingPlan plan = planMapper.selectById(id);
        if (plan == null) return R.fail("计划不存在");

        plan.setStatus("COMPLETED");
        plan.setFeedback(dto.getFeedback());
        plan.setEfficiencyScore(dto.getEfficiencyScore());
        planMapper.updateById(plan);

        // 写入学习数据
        if (plan.getSupplierRoute() != null) {
            Long tid = TenantContext.getTenantId();
            String combo = extractCombo(plan);

            LoadingHistory existing = historyMapper.selectOne(
                    new LambdaQueryWrapper<LoadingHistory>()
                            .eq(LoadingHistory::getTenantId, tid)
                            .eq(LoadingHistory::getSupplierCombo, combo));

            if (existing != null) {
                existing.setOccurrenceCount(existing.getOccurrenceCount() + 1);
                existing.setLastUsed(LocalDate.now());
                existing.setFeedback(dto.getFeedback());
                if (dto.getEfficiencyScore() != null && existing.getOverallScore() != null) {
                    double newScore = (existing.getOverallScore().doubleValue()
                            * (existing.getOccurrenceCount() - 1) + dto.getEfficiencyScore().doubleValue())
                            / existing.getOccurrenceCount();
                    existing.setOverallScore(BigDecimal.valueOf(newScore));
                }
                existing.setWeightUtilization(plan.getTotalWeight() != null && plan.getTotalWeight().doubleValue() > 0
                        ? plan.getTotalWeight().multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(33), 1, java.math.RoundingMode.HALF_UP)
                        : null);
                historyMapper.updateById(existing);
            } else {
                LoadingHistory h = new LoadingHistory();
                h.setTenantId(tid);
                h.setRegion(plan.getRegion());
                h.setSupplierCombo(combo);
                h.setSupplierCount(plan.getSupplierCount());
                h.setVehicleType(plan.getVehicleType());
                h.setOverallScore(dto.getEfficiencyScore());
                h.setFeedback(dto.getFeedback());
                h.setOccurrenceCount(1);
                h.setLastUsed(LocalDate.now());
                h.setWeightUtilization(plan.getTotalWeight() != null
                        ? plan.getTotalWeight().multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(33), 1, java.math.RoundingMode.HALF_UP)
                        : null);
                h.setCreateTime(LocalDateTime.now());
                historyMapper.insert(h);
            }
        }

        return R.ok();
    }

    @Operation(summary = "自学习历史数据")
    @GetMapping("/history")
    public R<List<LoadingHistory>> historyList(@RequestParam(required = false) String region) {
        Long tid = TenantContext.getTenantId();
        LambdaQueryWrapper<LoadingHistory> q = new LambdaQueryWrapper<LoadingHistory>()
                .eq(LoadingHistory::getTenantId, tid)
                .orderByDesc(LoadingHistory::getOverallScore);
        if (region != null) q.eq(LoadingHistory::getRegion, region);
        return R.ok(historyMapper.selectList(q));
    }

    @Operation(summary = "推荐组合评分")
    @GetMapping("/history/recommend")
    public R<List<Map<String, Object>>> recommend(@RequestParam(required = false) String region) {
        Long tid = TenantContext.getTenantId();
        LambdaQueryWrapper<LoadingHistory> q = new LambdaQueryWrapper<LoadingHistory>()
                .eq(LoadingHistory::getTenantId, tid)
                .ge(LoadingHistory::getOccurrenceCount, 2)
                .orderByDesc(LoadingHistory::getOverallScore);
        if (region != null) q.eq(LoadingHistory::getRegion, region);
        List<LoadingHistory> histories = historyMapper.selectList(q);

        List<Map<String, Object>> results = new java.util.ArrayList<>();
        for (LoadingHistory h : histories) {
            double recommendScore = loadingOptimizer.calcRecommendScore(
                    h.getOverallScore() != null ? h.getOverallScore().doubleValue() : 60,
                    h.getOccurrenceCount(),
                    h.getWeightUtilization() != null ? h.getWeightUtilization().doubleValue() : 80);
            Map<String, Object> item = new HashMap<>();
            item.put("history", h);
            item.put("recommendScore", Math.round(recommendScore * 10) / 10.0);
            results.add(item);
        }
        results.sort((a, b) -> Double.compare((double) b.get("recommendScore"), (double) a.get("recommendScore")));
        return R.ok(results);
    }

    private String extractCombo(LoadingPlan plan) {
        // Simplified: use supplierRoute or plan region as combo key
        return plan.getSupplierRoute() != null ? plan.getSupplierRoute() : plan.getRegion();
    }

    @Data
    public static class FeedbackDTO {
        private String feedback; // GOOD/NORMAL/BAD
        private BigDecimal efficiencyScore; // 0-100
    }
}
