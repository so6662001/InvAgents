package com.steelai.api.controller;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.domain.entity.Agreement;
import com.steelai.domain.entity.UserConsent;
import com.steelai.service.agreement.AgreementService;
import com.steelai.service.agreement.AgreementService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "协议与授权")
@RestController
@RequestMapping("/api/agreement")
@RequiredArgsConstructor
public class AgreementController {

    private final AgreementService agreementService;

    @Operation(summary = "获取需要确认的协议")
    @GetMapping("/pending")
    public R<List<PendingAgreement>> pending() {
        return R.ok(agreementService.getPending());
    }

    @Operation(summary = "企业级签署（管理员+密码验证）")
    @PostMapping("/consent")
    public R<Void> consent(@RequestBody ConsentRequest req, HttpServletRequest request) {
        req.setIpAddress(getIp(request));
        req.setDeviceInfo(request.getHeader("User-Agent"));
        agreementService.consentEnterprise(req);
        return R.ok();
    }

    @Operation(summary = "员工个人使用确认")
    @PostMapping("/employee-confirm")
    public R<Void> employeeConfirm(HttpServletRequest request) {
        agreementService.consentEmployee(getIp(request), request.getHeader("User-Agent"));
        return R.ok();
    }

    @Operation(summary = "撤回可选授权（管理员）")
    @PostMapping("/revoke")
    public R<Void> revoke(@RequestParam String agreementCode) {
        agreementService.revoke(agreementCode);
        return R.ok();
    }

    @Operation(summary = "企业授权状态")
    @GetMapping("/tenant-status")
    public R<List<Map<String, Object>>> tenantStatus() {
        return R.ok(agreementService.getTenantStatus());
    }

    @Operation(summary = "授权历史")
    @GetMapping("/history")
    public R<List<UserConsent>> history() {
        return R.ok(agreementService.getHistory());
    }

    @Operation(summary = "获取协议全文")
    @GetMapping("/{code}/content")
    public R<String> content(@PathVariable String code) {
        return R.ok(agreementService.getContent(code));
    }

    @Operation(summary = "协议历史版本列表")
    @GetMapping("/{code}/versions")
    public R<List<Agreement>> versions(@PathVariable String code) {
        return R.ok(agreementService.getVersions(code));
    }

    // ---- 平台管理 ----

    @Operation(summary = "管理：协议列表")
    @GetMapping("/admin/list")
    @RequirePermission("tenant:view")
    public R<List<Agreement>> adminList() {
        return R.ok(agreementService.listAll());
    }

    @Operation(summary = "管理：发布新版本")
    @PostMapping("/admin/publish")
    @RequirePermission("tenant:edit")
    public R<Agreement> publish(@RequestBody PublishRequest req) {
        return R.ok(agreementService.publishNewVersion(
                req.getCode(), req.getVersion(), req.getContent(),
                req.getSummaryOfChanges(), req.isRequireReconsent()));
    }

    private String getIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) ip = request.getRemoteAddr();
        return ip;
    }

    @Data
    public static class PublishRequest {
        private String code;
        private String version;
        private String content;
        private String summaryOfChanges;
        private boolean requireReconsent;
    }
}
