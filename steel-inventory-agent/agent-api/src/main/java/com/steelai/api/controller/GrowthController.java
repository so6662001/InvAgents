package com.steelai.api.controller;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.service.auth.AuthService;
import com.steelai.service.growth.*;
import java.math.BigDecimal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "增长运营")
@RestController
@RequestMapping("/api/growth")
@RequiredArgsConstructor
public class GrowthController {

    private final CalculatorService calculatorService;
    private final ShareService shareService;
    private final CaseStudyService caseService;
    private final MessageService messageService;
    private final AuthService authService;
    private final PaymentEventHandler paymentEventHandler;

    // ---- 算账模板 ----
    @Operation(summary = "计算ROI")
    @PostMapping("/calculator")
    public R<CalculatorResult> calculate(@RequestBody CalculatorService.CalcInput input) {
        return R.ok(calculatorService.calculate(input));
    }

    // ---- 分享 ----
    @Operation(summary = "创建分享链接")
    @PostMapping("/share/create")
    public R<ShareRecord> createShare(@RequestParam String templateCode,
                                       @RequestParam(defaultValue = "INVITE") String shareType) {
        SysUser user = authService.getCurrentUser();
        Long userId = user != null ? user.getId() : 0L;
        Long tenantId = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : 0L;
        return R.ok(shareService.createShare(userId, tenantId, templateCode, shareType));
    }

    @Operation(summary = "通过分享码查询")
    @GetMapping("/share/{code}")
    public R<ShareRecord> getShare(@PathVariable String code) {
        return R.ok(shareService.getByCode(code));
    }

    @Operation(summary = "我的分享记录")
    @GetMapping("/share/mine")
    public R<List<ShareRecord>> myShares() {
        SysUser user = authService.getCurrentUser();
        return R.ok(shareService.listBySharer(user != null ? user.getId() : 0L));
    }

    // ---- 案例中心 ----
    @Operation(summary = "已发布案例列表(面向用户)")
    @GetMapping("/cases")
    public R<List<CaseStudy>> publishedCases(@RequestParam(required = false) String industry,
                                               @RequestParam(required = false) String scale) {
        return R.ok(caseService.listPublished(industry, scale));
    }

    @Operation(summary = "推荐案例")
    @GetMapping("/cases/recommend")
    public R<List<CaseStudy>> recommendCases(@RequestParam(required = false) String industry,
                                               @RequestParam(required = false) String scale,
                                               @RequestParam(required = false) String highlight) {
        return R.ok(caseService.recommend(industry, scale, highlight));
    }

    @Operation(summary = "案例详情(自动计数)")
    @GetMapping("/cases/{id}")
    public R<CaseStudy> caseDetail(@PathVariable Long id) {
        caseService.incrementView(id);
        return R.ok(caseService.listAll().stream()
                .filter(c -> c.getId().equals(id)).findFirst().orElse(null));
    }

    @Operation(summary = "创建案例(管理员)")
    @PostMapping("/cases")
    public R<Void> createCase(@RequestBody CaseStudy cs) {
        caseService.create(cs);
        return R.ok();
    }

    @Operation(summary = "提交审核")
    @PostMapping("/cases/{id}/submit")
    public R<Void> submitCase(@PathVariable Long id) {
        caseService.submitForReview(id);
        return R.ok();
    }

    @Operation(summary = "审核通过")
    @PostMapping("/cases/{id}/approve")
    @RequirePermission("tenant:edit")
    public R<Void> approveCase(@PathVariable Long id) {
        caseService.approve(id, "admin");
        return R.ok();
    }

    @Operation(summary = "审核驳回")
    @PostMapping("/cases/{id}/reject")
    @RequirePermission("tenant:edit")
    public R<Void> rejectCase(@PathVariable Long id) {
        caseService.reject(id, "admin");
        return R.ok();
    }

    @Operation(summary = "全部案例(管理后台)")
    @GetMapping("/cases/admin")
    public R<List<CaseStudy>> allCases() {
        return R.ok(caseService.listAll());
    }

    // ---- 消息/站内信 ----
    @Operation(summary = "我的站内信")
    @GetMapping("/messages")
    public R<List<MessageLog>> inbox(@RequestParam(defaultValue = "20") int limit) {
        SysUser user = authService.getCurrentUser();
        if (user == null) return R.ok(List.of());
        return R.ok(messageService.getInbox(user.getTenantId(), user.getId(), limit));
    }

    @Operation(summary = "未读消息数")
    @GetMapping("/messages/unread")
    public R<Long> unread() {
        SysUser user = authService.getCurrentUser();
        if (user == null) return R.ok(0L);
        return R.ok(messageService.getUnreadCount(user.getTenantId(), user.getId()));
    }

    @Operation(summary = "标记已读")
    @PostMapping("/messages/{id}/read")
    public R<Void> markRead(@PathVariable Long id) {
        messageService.markRead(id);
        return R.ok();
    }

    @Operation(summary = "全部已读")
    @PostMapping("/messages/read-all")
    public R<Void> markAllRead() {
        SysUser user = authService.getCurrentUser();
        if (user != null) messageService.markAllRead(user.getTenantId(), user.getId());
        return R.ok();
    }

    @Operation(summary = "消息偏好设置-查询")
    @GetMapping("/messages/preference")
    public R<UserPreference> getPreference() {
        SysUser user = authService.getCurrentUser();
        if (user == null) return R.fail("未登录");
        return R.ok(messageService.getPreference(user.getTenantId(), user.getId()));
    }

    @Operation(summary = "消息偏好设置-保存")
    @PostMapping("/messages/preference")
    public R<Void> savePreference(@RequestBody UserPreference pref) {
        messageService.updatePreference(pref);
        return R.ok();
    }

    // ---- 付费事件（支付回调调用）----

    @Operation(summary = "触发付费事件（分配裂变利益）")
    @PostMapping("/payment/notify")
    @RequirePermission("tenant:edit")
    public R<Void> onPayment(@RequestParam Long userId, @RequestParam Long tenantId,
                              @RequestParam BigDecimal amount) {
        paymentEventHandler.onPayment(userId, tenantId, amount);
        return R.ok();
    }

    @Operation(summary = "触发续费事件（师徒续费分成）")
    @PostMapping("/renewal/notify")
    @RequirePermission("tenant:edit")
    public R<Void> onRenewal(@RequestParam Long userId, @RequestParam BigDecimal amount) {
        paymentEventHandler.onRenewal(userId, amount);
        return R.ok();
    }
}
