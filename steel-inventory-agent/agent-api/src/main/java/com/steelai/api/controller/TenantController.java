package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.model.R;
import com.steelai.domain.entity.Tenant;
import com.steelai.domain.mapper.TenantMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "企业/租户管理")
@RestController
@RequestMapping("/api/tenant")
@RequiredArgsConstructor
public class TenantController {

    private final TenantMapper tenantMapper;

    @Operation(summary = "企业列表")
    @GetMapping("/list")
    public R<List<Tenant>> list() {
        return R.ok(tenantMapper.selectList(
                new LambdaQueryWrapper<Tenant>().orderByDesc(Tenant::getCreateTime)));
    }

    @Operation(summary = "企业详情")
    @GetMapping("/{id}")
    public R<Tenant> detail(@PathVariable Long id) {
        return R.ok(tenantMapper.selectById(id));
    }

    @Operation(summary = "新增企业")
    @PostMapping
    public R<Void> add(@RequestBody Tenant tenant) {
        tenant.setCreateTime(LocalDateTime.now());
        tenant.setUpdateTime(LocalDateTime.now());
        tenantMapper.insert(tenant);
        return R.ok();
    }

    @Operation(summary = "更新企业")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody Tenant tenant) {
        tenant.setId(id);
        tenant.setUpdateTime(LocalDateTime.now());
        tenantMapper.updateById(tenant);
        return R.ok();
    }

    @Operation(summary = "启用/禁用企业")
    @PostMapping("/{id}/toggle")
    public R<Void> toggle(@PathVariable Long id) {
        Tenant t = tenantMapper.selectById(id);
        if (t != null) {
            t.setStatus(t.getStatus() == 1 ? 0 : 1);
            t.setUpdateTime(LocalDateTime.now());
            tenantMapper.updateById(t);
        }
        return R.ok();
    }
}
