package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.domain.dto.ReplenishPreviewDTO;
import com.steelai.domain.vo.ReplenishPreviewVO;
import com.steelai.service.replenish.ReplenishmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "智能补货")
@RestController
@RequestMapping("/api/replenish")
@RequiredArgsConstructor
public class ReplenishmentController {

    private final ReplenishmentService replenishmentService;

    @Operation(summary = "补货预览（按系数/按总吨位/按预算）")
    @PostMapping("/preview")
    public R<ReplenishPreviewVO> preview(@RequestBody ReplenishPreviewDTO dto) {
        return R.ok(replenishmentService.preview(dto));
    }
}
