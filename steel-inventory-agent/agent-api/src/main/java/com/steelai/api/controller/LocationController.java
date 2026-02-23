package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.domain.vo.LocationSuggestionVO;
import com.steelai.service.location.LocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "库位优化")
@RestController
@RequestMapping("/api/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    @Operation(summary = "库位建议列表")
    @GetMapping("/suggestions")
    public R<List<LocationSuggestionVO>> suggestions() {
        return R.ok(locationService.listSuggestions());
    }

    @Operation(summary = "手动触发库位优化")
    @PostMapping("/optimize")
    public R<Integer> optimize(
            @RequestParam(required = false) String warehouseCode) {
        return R.ok(locationService.optimizeLocations(warehouseCode));
    }
}
