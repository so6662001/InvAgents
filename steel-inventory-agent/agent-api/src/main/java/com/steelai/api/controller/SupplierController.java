package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "供应商管理")
@RestController
@RequestMapping("/api/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierMapper supplierMapper;
    private final SupplierInventoryMapper invMapper;
    private final SupplierPriceMapper priceMapper;
    private final SettlementConfigMapper settlementMapper;
    private final RebatePolicyMapper rebateMapper;
    private final VehicleConfigMapper vehicleMapper;

    @GetMapping("/list")
    @Operation(summary = "供应商列表")
    public R<List<Supplier>> list(@RequestParam(required = false) String keyword) {
        Long tid = TenantContext.getTenantId();
        LambdaQueryWrapper<Supplier> q = new LambdaQueryWrapper<Supplier>().eq(Supplier::getTenantId, tid);
        if (keyword != null) q.like(Supplier::getSupplierName, keyword);
        return R.ok(supplierMapper.selectList(q));
    }

    @PostMapping
    @Operation(summary = "新增供应商")
    public R<Void> add(@RequestBody Supplier s) {
        s.setTenantId(TenantContext.getTenantId());
        s.setCreateTime(LocalDateTime.now());
        s.setUpdateTime(LocalDateTime.now());
        supplierMapper.insert(s);
        return R.ok();
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新供应商")
    public R<Void> update(@PathVariable Long id, @RequestBody Supplier s) {
        s.setId(id); s.setTenantId(TenantContext.getTenantId()); s.setUpdateTime(LocalDateTime.now());
        supplierMapper.updateById(s);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) { supplierMapper.deleteById(id); return R.ok(); }

    // ---- 供应商库存 ----
    @GetMapping("/inventory")
    @Operation(summary = "供应商库存列表")
    public R<List<SupplierInventory>> inventoryList(@RequestParam(required = false) Long supplierId) {
        LambdaQueryWrapper<SupplierInventory> q = new LambdaQueryWrapper<SupplierInventory>()
                .eq(SupplierInventory::getTenantId, TenantContext.getTenantId());
        if (supplierId != null) q.eq(SupplierInventory::getSupplierId, supplierId);
        return R.ok(invMapper.selectList(q));
    }

    @PostMapping("/inventory")
    public R<Void> addInventory(@RequestBody SupplierInventory inv) {
        inv.setTenantId(TenantContext.getTenantId()); inv.setUpdateTime(LocalDateTime.now());
        invMapper.insert(inv); return R.ok();
    }

    @PutMapping("/inventory/{id}")
    public R<Void> updateInventory(@PathVariable Long id, @RequestBody SupplierInventory inv) {
        inv.setId(id); inv.setUpdateTime(LocalDateTime.now()); invMapper.updateById(inv); return R.ok();
    }

    @DeleteMapping("/inventory/{id}")
    public R<Void> deleteInventory(@PathVariable Long id) { invMapper.deleteById(id); return R.ok(); }

    // ---- 供应商报价 ----
    @GetMapping("/price")
    @Operation(summary = "供应商报价列表")
    public R<List<SupplierPrice>> priceList(@RequestParam(required = false) Long supplierId,
                                             @RequestParam(required = false) String spec) {
        LambdaQueryWrapper<SupplierPrice> q = new LambdaQueryWrapper<SupplierPrice>()
                .eq(SupplierPrice::getTenantId, TenantContext.getTenantId());
        if (supplierId != null) q.eq(SupplierPrice::getSupplierId, supplierId);
        if (spec != null) q.like(SupplierPrice::getSpec, spec);
        return R.ok(priceMapper.selectList(q));
    }

    @PostMapping("/price")
    public R<Void> addPrice(@RequestBody SupplierPrice p) {
        p.setTenantId(TenantContext.getTenantId()); p.setCreateTime(LocalDateTime.now());
        priceMapper.insert(p); return R.ok();
    }

    @PutMapping("/price/{id}")
    public R<Void> updatePrice(@PathVariable Long id, @RequestBody SupplierPrice p) {
        p.setId(id); priceMapper.updateById(p); return R.ok();
    }

    @DeleteMapping("/price/{id}")
    public R<Void> deletePrice(@PathVariable Long id) { priceMapper.deleteById(id); return R.ok(); }

    // ---- 结算方式 ----
    @GetMapping("/settlement")
    public R<List<SettlementConfig>> settlementList() {
        return R.ok(settlementMapper.selectList(new LambdaQueryWrapper<SettlementConfig>()
                .eq(SettlementConfig::getTenantId, TenantContext.getTenantId())));
    }

    @PostMapping("/settlement")
    public R<Void> addSettlement(@RequestBody SettlementConfig c) {
        c.setTenantId(TenantContext.getTenantId()); c.setCreateTime(LocalDateTime.now());
        settlementMapper.insert(c); return R.ok();
    }

    @PutMapping("/settlement/{id}")
    public R<Void> updateSettlement(@PathVariable Long id, @RequestBody SettlementConfig c) {
        c.setId(id); settlementMapper.updateById(c); return R.ok();
    }

    // ---- 返利政策 ----
    @GetMapping("/rebate")
    public R<List<RebatePolicy>> rebateList(@RequestParam(required = false) Long supplierId) {
        LambdaQueryWrapper<RebatePolicy> q = new LambdaQueryWrapper<RebatePolicy>()
                .eq(RebatePolicy::getTenantId, TenantContext.getTenantId());
        if (supplierId != null) q.eq(RebatePolicy::getSupplierId, supplierId);
        return R.ok(rebateMapper.selectList(q));
    }

    @PostMapping("/rebate")
    public R<Void> addRebate(@RequestBody RebatePolicy r) {
        r.setTenantId(TenantContext.getTenantId()); r.setCreateTime(LocalDateTime.now());
        rebateMapper.insert(r); return R.ok();
    }

    // ---- 车辆配置 ----
    @GetMapping("/vehicle")
    public R<List<VehicleConfig>> vehicleList() {
        return R.ok(vehicleMapper.selectList(new LambdaQueryWrapper<VehicleConfig>()
                .eq(VehicleConfig::getTenantId, TenantContext.getTenantId())));
    }

    @PostMapping("/vehicle")
    public R<Void> addVehicle(@RequestBody VehicleConfig v) {
        v.setTenantId(TenantContext.getTenantId()); v.setCreateTime(LocalDateTime.now());
        vehicleMapper.insert(v); return R.ok();
    }

    @PutMapping("/vehicle/{id}")
    public R<Void> updateVehicle(@PathVariable Long id, @RequestBody VehicleConfig v) {
        v.setId(id); vehicleMapper.updateById(v); return R.ok();
    }
}
