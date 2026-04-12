package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.service.analytics.AnalyticsService;
import com.steelai.service.auth.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "数据分析与埋点")
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final AuthService authService;

    @Operation(summary = "批量上报埋点数据")
    @PostMapping("/batch")
    public R<Void> batch(@RequestBody List<Map<String, Object>> items) {
        Long tenantId = TenantContext.getTenantId();
        var user = authService.getCurrentUser();
        String userId = user != null ? user.getUsername() : "anonymous";
        analyticsService.batchSave(tenantId, userId, items);
        return R.ok();
    }

    @Operation(summary = "页面热度报表")
    @GetMapping("/report/page-heatmap")
    public R<List<Map<String, Object>>> pageHeatmap(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "7") int days) {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days);
        return R.ok(analyticsService.getPageHeatmap(tenantId, start, end));
    }

    @Operation(summary = "功能使用排行")
    @GetMapping("/report/feature-ranking")
    public R<List<Map<String, Object>>> featureRanking(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "30") int days) {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days);
        return R.ok(analyticsService.getFeatureRanking(tenantId, start, end));
    }

    @Operation(summary = "用户活跃分析")
    @GetMapping("/report/user-activity")
    public R<Map<String, Object>> userActivity(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "30") int days) {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days);
        return R.ok(analyticsService.getUserActivity(tenantId, start, end));
    }
}
