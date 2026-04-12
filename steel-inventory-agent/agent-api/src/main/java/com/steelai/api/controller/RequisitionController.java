package com.steelai.api.controller;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.domain.dto.RequisitionCreateDTO;
import com.steelai.domain.vo.RequisitionVO;
import com.steelai.service.replenish.RequisitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "请购单管理")
@RestController
@RequestMapping("/api/requisition")
@RequiredArgsConstructor
public class RequisitionController {

    private final RequisitionService requisitionService;

    @Operation(summary = "创建请购单")
    @PostMapping("/create")
    public R<Long> create(@RequestBody RequisitionCreateDTO dto) {
        return R.ok(requisitionService.create(dto));
    }

    @Operation(summary = "请购单列表")
    @GetMapping("/list")
    public R<List<RequisitionVO>> list(@RequestParam(required = false) String status) {
        return R.ok(requisitionService.list(status));
    }

    @Operation(summary = "请购单详情")
    @GetMapping("/{id}")
    public R<RequisitionVO> detail(@PathVariable Long id) {
        return R.ok(requisitionService.detail(id));
    }

    @Operation(summary = "提交审核")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        requisitionService.submit(id);
        return R.ok();
    }

    @Operation(summary = "审核通过")
    @PostMapping("/{id}/approve")
    @RequirePermission("requisition:approve")
    public R<Void> approve(@PathVariable Long id,
                           @RequestParam(defaultValue = "当前用户") String auditor) {
        requisitionService.approve(id, auditor);
        return R.ok();
    }

    @Operation(summary = "驳回")
    @PostMapping("/{id}/reject")
    @RequirePermission("requisition:approve")
    public R<Void> reject(@PathVariable Long id,
                          @RequestParam(defaultValue = "当前用户") String auditor) {
        requisitionService.reject(id, auditor);
        return R.ok();
    }
}
