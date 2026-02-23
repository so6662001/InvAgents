package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.steelai.common.model.R;
import com.steelai.domain.dto.InventoryQueryDTO;
import com.steelai.domain.vo.InventoryDetailVO;
import com.steelai.domain.vo.InventoryOverviewVO;
import com.steelai.service.inventory.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "库存管理")
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @Operation(summary = "库存概览仪表板")
    @GetMapping("/overview")
    public R<InventoryOverviewVO> overview() {
        return R.ok(inventoryService.getOverview());
    }

    @Operation(summary = "库存明细查询")
    @GetMapping("/list")
    public R<IPage<InventoryDetailVO>> list(InventoryQueryDTO query) {
        return R.ok(inventoryService.queryInventory(query));
    }

    @Operation(summary = "积压库存列表")
    @GetMapping("/backlog")
    public R<IPage<InventoryDetailVO>> backlog(InventoryQueryDTO query) {
        query.setStatus("BACKLOG");
        return R.ok(inventoryService.queryInventory(query));
    }

    @Operation(summary = "滞销库存列表")
    @GetMapping("/slow-moving")
    public R<IPage<InventoryDetailVO>> slowMoving(InventoryQueryDTO query) {
        query.setStatus("SLOW_MOVING");
        return R.ok(inventoryService.queryInventory(query));
    }

    @Operation(summary = "缺货商品列表")
    @GetMapping("/shortage")
    public R<IPage<InventoryDetailVO>> shortage(InventoryQueryDTO query) {
        query.setStatus("SHORTAGE");
        return R.ok(inventoryService.queryInventory(query));
    }
}
