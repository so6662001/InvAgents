package com.steelai.api.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.service.auth.AuthService;
import com.steelai.service.growth.ViralService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "裂变增长")
@RestController
@RequestMapping("/api/viral")
@RequiredArgsConstructor
public class ViralController {

    private final ViralService viralService;
    private final AuthService authService;

    // ---- 拼团 ----
    @Operation(summary = "发起拼团")
    @PostMapping("/group/create")
    public R<GroupBuy> createGroup(@RequestParam String planType) {
        StpUtil.checkLogin();
        SysUser user = authService.getCurrentUser();
        return R.ok(viralService.createGroup(planType, user != null ? user.getId() : 0L));
    }

    @Operation(summary = "查看拼团")
    @GetMapping("/group/{code}")
    public R<GroupBuy> getGroup(@PathVariable String code) {
        return R.ok(viralService.getGroup(code));
    }

    @Operation(summary = "加入拼团")
    @PostMapping("/group/{code}/join")
    public R<Void> joinGroup(@PathVariable String code, @RequestParam(required = false) String companyName) {
        StpUtil.checkLogin();
        SysUser user = authService.getCurrentUser();
        Long tid = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : 0L;
        viralService.joinGroup(code, user != null ? user.getId() : 0L, tid, companyName);
        return R.ok();
    }

    @Operation(summary = "当前可参与的拼团")
    @GetMapping("/group/open")
    public R<List<GroupBuy>> openGroups() {
        return R.ok(viralService.listOpenGroups());
    }

    // ---- 砍价 ----
    @Operation(summary = "发起砍价")
    @PostMapping("/bargain/create")
    public R<Bargain> createBargain(@RequestParam(defaultValue = "2998") BigDecimal originalPrice) {
        StpUtil.checkLogin();
        SysUser user = authService.getCurrentUser();
        return R.ok(viralService.createBargain(user != null ? user.getId() : 0L, originalPrice));
    }

    @Operation(summary = "查看砍价")
    @GetMapping("/bargain/{code}")
    public R<Bargain> getBargain(@PathVariable String code) {
        return R.ok(viralService.getBargain(code));
    }

    @Operation(summary = "帮砍一刀")
    @PostMapping("/bargain/{code}/cut")
    public R<BigDecimal> helpCut(@PathVariable String code, @RequestParam String helperName) {
        return R.ok(viralService.helpCut(code, helperName));
    }

    // ---- 师徒 ----
    @Operation(summary = "绑定师徒关系")
    @PostMapping("/mentor/bind")
    public R<Void> bindMentor(@RequestParam Long mentorUserId, @RequestParam Long menteeUserId) {
        StpUtil.checkLogin();
        Long tid = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : 0L;
        viralService.bindMentor(mentorUserId, menteeUserId, tid);
        return R.ok();
    }

    @Operation(summary = "我的徒弟")
    @GetMapping("/mentor/mentees")
    public R<List<Mentorship>> myMentees() {
        SysUser user = authService.getCurrentUser();
        return R.ok(viralService.listMentees(user != null ? user.getId() : 0L));
    }

    // ---- 功能解锁 ----
    @Operation(summary = "我的解锁进度")
    @GetMapping("/unlock/progress")
    public R<List<FeatureUnlock>> unlockProgress() {
        SysUser user = authService.getCurrentUser();
        return R.ok(viralService.getUnlockProgress(user != null ? user.getId() : 0L));
    }

    @Operation(summary = "推进解锁任务")
    @PostMapping("/unlock/progress/{featureCode}")
    public R<Void> incrementUnlock(@PathVariable String featureCode) {
        SysUser user = authService.getCurrentUser();
        viralService.incrementProgress(user != null ? user.getId() : 0L, featureCode);
        return R.ok();
    }
}
