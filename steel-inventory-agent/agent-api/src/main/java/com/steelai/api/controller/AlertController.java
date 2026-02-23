package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.domain.vo.AlertVO;
import com.steelai.service.monitor.InventoryMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "预警管理")
@RestController
@RequestMapping("/api/alert")
@RequiredArgsConstructor
public class AlertController {

    private final InventoryMonitorService monitorService;

    @Operation(summary = "预警列表")
    @GetMapping("/list")
    public R<List<AlertVO>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer handled) {
        return R.ok(monitorService.listAlerts(type, handled));
    }

    @Operation(summary = "手动触发库存检测")
    @PostMapping("/check")
    public R<Integer> check() {
        return R.ok(monitorService.runFullCheck());
    }

    @Operation(summary = "处理预警")
    @PostMapping("/handle/{id}")
    public R<Void> handle(@PathVariable Long id) {
        monitorService.handleAlert(id);
        return R.ok();
    }
}
