package com.steelai.api.controller;

import com.steelai.common.model.R;
import com.steelai.service.auth.WxAuthService;
import com.steelai.service.auth.WxAuthService.WxLoginResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "微信登录")
@RestController
@RequestMapping("/api/wx")
@RequiredArgsConstructor
public class WxAuthController {

    private final WxAuthService wxAuthService;

    @Operation(summary = "获取微信扫码登录URL")
    @GetMapping("/auth-url")
    public R<Map<String, String>> getAuthUrl(@RequestParam(defaultValue = "") String shareCode) {
        if (!wxAuthService.isConfigured()) {
            return R.fail("微信登录未配置");
        }
        String state = shareCode.isEmpty() ? "login" : "share_" + shareCode;
        String url = wxAuthService.getAuthUrl(state);
        return R.ok(Map.of("authUrl", url, "state", state));
    }

    @Operation(summary = "微信授权回调")
    @GetMapping("/callback")
    public R<WxLoginResult> callback(@RequestParam String code,
                                      @RequestParam(defaultValue = "") String state) {
        String shareCode = state.startsWith("share_") ? state.substring(6) : null;
        WxLoginResult result = wxAuthService.handleCallback(code, shareCode);
        if (!result.isSuccess()) {
            return R.fail(result.getMessage());
        }
        return R.ok(result);
    }

    @Operation(summary = "检查微信登录是否可用")
    @GetMapping("/available")
    public R<Boolean> available() {
        return R.ok(wxAuthService.isConfigured());
    }
}
