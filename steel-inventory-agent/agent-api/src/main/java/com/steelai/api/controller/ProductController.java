package com.steelai.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.Product;
import com.steelai.domain.mapper.ProductMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Tag(name = "商品管理")
@RestController
@RequestMapping("/api/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductMapper productMapper;

    @Operation(summary = "商品列表（分页）")
    @GetMapping("/list")
    public R<IPage<Product>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        Long tenantId = TenantContext.getTenantId();
        LambdaQueryWrapper<Product> q = new LambdaQueryWrapper<Product>()
                .eq(Product::getTenantId, tenantId)
                .orderByDesc(Product::getUpdateTime);
        if (keyword != null && !keyword.isEmpty()) {
            q.and(w -> w.like(Product::getProductName, keyword)
                    .or().like(Product::getProductCode, keyword)
                    .or().like(Product::getSpec, keyword));
        }
        if (category != null) q.eq(Product::getCategory, category);
        return R.ok(productMapper.selectPage(new Page<>(page, size), q));
    }

    @Operation(summary = "商品详情")
    @GetMapping("/{id}")
    public R<Product> detail(@PathVariable Long id) {
        return R.ok(productMapper.selectById(id));
    }

    @Operation(summary = "新增商品")
    @PostMapping
    public R<Void> add(@RequestBody Product product) {
        product.setTenantId(TenantContext.getTenantId());
        product.setCreateTime(LocalDateTime.now());
        product.setUpdateTime(LocalDateTime.now());
        productMapper.insert(product);
        return R.ok();
    }

    @Operation(summary = "更新商品")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody Product product) {
        product.setId(id);
        product.setTenantId(TenantContext.getTenantId());
        product.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(product);
        return R.ok();
    }

    @Operation(summary = "删除商品")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        productMapper.deleteById(id);
        return R.ok();
    }
}
