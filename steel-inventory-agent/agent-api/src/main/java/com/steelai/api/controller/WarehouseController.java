package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.WarehouseLocation;
import com.steelai.domain.mapper.WarehouseLocationMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "仓库库位管理")
@RestController
@RequestMapping("/api/warehouse")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseLocationMapper locationMapper;

    @Operation(summary = "库位列表")
    @GetMapping("/location/list")
    public R<List<WarehouseLocation>> list(
            @RequestParam(required = false) String warehouseCode,
            @RequestParam(required = false) String zone) {
        Long tenantId = TenantContext.getTenantId();
        LambdaQueryWrapper<WarehouseLocation> q = new LambdaQueryWrapper<WarehouseLocation>()
                .eq(WarehouseLocation::getTenantId, tenantId)
                .orderByAsc(WarehouseLocation::getWarehouseCode)
                .orderByAsc(WarehouseLocation::getLocationCode);
        if (warehouseCode != null) q.eq(WarehouseLocation::getWarehouseCode, warehouseCode);
        if (zone != null) q.eq(WarehouseLocation::getZone, zone);
        return R.ok(locationMapper.selectList(q));
    }

    @Operation(summary = "新增库位")
    @PostMapping("/location")
    public R<Void> add(@RequestBody WarehouseLocation loc) {
        loc.setTenantId(TenantContext.getTenantId());
        loc.setCreateTime(LocalDateTime.now());
        locationMapper.insert(loc);
        return R.ok();
    }

    @Operation(summary = "更新库位")
    @PutMapping("/location/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody WarehouseLocation loc) {
        loc.setId(id);
        loc.setTenantId(TenantContext.getTenantId());
        locationMapper.updateById(loc);
        return R.ok();
    }

    @Operation(summary = "删除库位")
    @DeleteMapping("/location/{id}")
    public R<Void> delete(@PathVariable Long id) {
        locationMapper.deleteById(id);
        return R.ok();
    }
}
