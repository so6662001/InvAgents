package com.steelai.api.controller;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.service.riskcontrol.RiskControlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "风控中心")
@RestController
@RequestMapping("/api/risk")
@RequiredArgsConstructor
public class RiskControlController {

    private final RiskControlService riskControlService;

    @Operation(summary = "风控看板（老板首页）")
    @GetMapping("/dashboard")
    @RequirePermission("risk:view")
    public R<RiskControlService.RiskDashboard> dashboard() {
        return R.ok(riskControlService.getDashboard());
    }

    @Operation(summary = "手动触发风控计算")
    @PostMapping("/calculate")
    @RequirePermission("risk:refresh")
    public R<Void> calculate() {
        riskControlService.runDailyCalculation();
        return R.ok();
    }
}
