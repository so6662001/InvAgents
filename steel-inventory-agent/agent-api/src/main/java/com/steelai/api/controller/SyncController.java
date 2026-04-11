package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.domain.entity.SyncLog;
import com.steelai.service.sync.ErpSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "ERP数据同步")
@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class SyncController {

    private final ErpSyncService syncService;

    @Operation(summary = "手动全量同步（商品+库存+近N天单据）")
    @PostMapping("/full")
    public R<Map<String, SyncLog>> fullSync(@RequestParam(defaultValue = "365") int days) {
        return R.ok(syncService.fullSync(days));
    }

    @Operation(summary = "手动增量同步（近N小时单据）")
    @PostMapping("/incremental")
    public R<Map<String, SyncLog>> incremental(@RequestParam(defaultValue = "48") int hours) {
        return R.ok(syncService.incrementalSync(hours));
    }

    @Operation(summary = "仅同步商品")
    @PostMapping("/products")
    public R<SyncLog> syncProducts() {
        return R.ok(syncService.syncProducts());
    }

    @Operation(summary = "仅同步库存")
    @PostMapping("/inventory")
    public R<SyncLog> syncInventory() {
        return R.ok(syncService.syncInventory());
    }

    @Operation(summary = "同步日志列表")
    @GetMapping("/logs")
    public R<List<SyncLog>> logs(@RequestParam(defaultValue = "50") int limit) {
        return R.ok(syncService.listLogs(limit));
    }
}
