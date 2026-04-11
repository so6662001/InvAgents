package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.ShippingRoute;
import com.steelai.domain.mapper.ShippingRouteMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "运输路线配置")
@RestController
@RequestMapping("/api/shipping-route")
@RequiredArgsConstructor
public class ShippingRouteController {

    private final ShippingRouteMapper routeMapper;

    @Operation(summary = "运输路线列表")
    @GetMapping("/list")
    public R<List<ShippingRoute>> list(
            @RequestParam(required = false) String producer,
            @RequestParam(required = false) String transportMode) {
        Long tenantId = TenantContext.getTenantId();
        LambdaQueryWrapper<ShippingRoute> q = new LambdaQueryWrapper<ShippingRoute>()
                .eq(ShippingRoute::getTenantId, tenantId)
                .orderByAsc(ShippingRoute::getProducer)
                .orderByAsc(ShippingRoute::getPriority);
        if (producer != null) q.like(ShippingRoute::getProducer, producer);
        if (transportMode != null) q.eq(ShippingRoute::getTransportMode, transportMode);
        return R.ok(routeMapper.selectList(q));
    }

    @Operation(summary = "新增运输路线")
    @PostMapping
    public R<Void> add(@RequestBody ShippingRoute route) {
        route.setTenantId(TenantContext.getTenantId());
        route.setCreateTime(LocalDateTime.now());
        routeMapper.insert(route);
        return R.ok();
    }

    @Operation(summary = "更新运输路线")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody ShippingRoute route) {
        route.setId(id);
        route.setTenantId(TenantContext.getTenantId());
        routeMapper.updateById(route);
        return R.ok();
    }

    @Operation(summary = "删除运输路线")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        routeMapper.deleteById(id);
        return R.ok();
    }
}
