package com.steelai.service.agreement;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.steelai.common.exception.BizException;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.Agreement;
import com.steelai.domain.entity.SysUser;
import com.steelai.domain.entity.UserConsent;
import com.steelai.domain.mapper.AgreementMapper;
import com.steelai.domain.mapper.UserConsentMapper;
import com.steelai.service.auth.AuthService;
import com.steelai.service.oss.OssService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgreementService {

    private final AgreementMapper agreementMapper;
    private final UserConsentMapper consentMapper;
    private final AuthService authService;
    private final OssService ossService;
    private final ObjectMapper objectMapper;

    /**
     * 获取当前用户需要确认的协议列表
     */
    public List<PendingAgreement> getPending() {
        SysUser user = authService.getCurrentUser();
        if (user == null) return Collections.emptyList();

        Long tenantId = user.getTenantId();
        boolean isAdmin = "TENANT_ADMIN".equals(user.getRoleCode())
                || "SUPER_ADMIN".equals(user.getRoleCode());

        List<Agreement> published = agreementMapper.selectList(
                new LambdaQueryWrapper<Agreement>().eq(Agreement::getStatus, "PUBLISHED"));

        List<PendingAgreement> pending = new ArrayList<>();

        for (Agreement ag : published) {
            boolean isEnterprise = "ENTERPRISE".equals(ag.getConsentLevel());
            boolean isEmployee = "EMPLOYEE".equals(ag.getConsentLevel());

            if (isEnterprise && !isAdmin) {
                // 员工不需要确认企业级协议，但要检查企业是否已确认
                if (ag.getMandatory() == 1) {
                    UserConsent tenantConsent = getLatestConsent(tenantId, ag.getAgreementCode(), "ENTERPRISE");
                    if (tenantConsent == null || !"AGREE".equals(tenantConsent.getAction())
                            || !ag.getVersion().equals(tenantConsent.getAgreementVersion())) {
                        PendingAgreement pa = new PendingAgreement();
                        pa.setAgreement(ag);
                        pa.setType("ENTERPRISE_NOT_CONFIRMED");
                        pa.setMessage("请联系企业管理员确认最新协议");
                        pending.add(pa);
                    }
                }
                continue;
            }

            if (isEnterprise && isAdmin) {
                UserConsent consent = getLatestConsent(tenantId, ag.getAgreementCode(), "ENTERPRISE");
                boolean needConfirm = consent == null
                        || !"AGREE".equals(consent.getAction())
                        || (ag.getRequireReconsent() == 1 && !ag.getVersion().equals(consent.getAgreementVersion()));

                if (needConfirm && ag.getMandatory() == 1) {
                    PendingAgreement pa = new PendingAgreement();
                    pa.setAgreement(ag);
                    pa.setType("ENTERPRISE_MANDATORY");
                    pa.setPreviousVersion(consent != null ? consent.getAgreementVersion() : null);
                    pending.add(pa);
                }
            }

            if (isEmployee) {
                UserConsent consent = getLatestConsent(tenantId, ag.getAgreementCode(), "PERSONAL");
                if (consent == null || !"AGREE".equals(consent.getAction())) {
                    PendingAgreement pa = new PendingAgreement();
                    pa.setAgreement(ag);
                    pa.setType("EMPLOYEE_CONFIRM");
                    pending.add(pa);
                }
            }
        }

        return pending;
    }

    /**
     * 企业级签署（企业管理员，需密码验证）
     */
    @Transactional
    public void consentEnterprise(ConsentRequest req) {
        SysUser user = authService.getCurrentUser();
        if (user == null) throw new BizException(401, "未登录");
        if (!"TENANT_ADMIN".equals(user.getRoleCode()) && !"SUPER_ADMIN".equals(user.getRoleCode())) {
            throw new BizException(403, "仅企业管理员可代表企业签署协议");
        }

        // 密码二次验证
        if (req.getPassword() == null || req.getPassword().isEmpty()) {
            throw new BizException("企业级签署需要密码验证");
        }
        try {
            authService.login(user.getUsername(), req.getPassword());
        } catch (Exception e) {
            throw new BizException("密码验证失败");
        }

        Long tenantId = user.getTenantId();

        for (String code : req.getAgreementCodes()) {
            Agreement ag = getLatestPublished(code);
            if (ag == null) continue;

            UserConsent consent = new UserConsent();
            consent.setTenantId(tenantId);
            consent.setUserId(user.getId());
            consent.setUserRole(user.getRoleCode());
            consent.setAgreementCode(code);
            consent.setAgreementVersion(ag.getVersion());
            consent.setAgreementId(ag.getId());
            consent.setContentHash(ag.getContentHash());
            consent.setAction("AGREE");
            consent.setConsentScope("ENTERPRISE");
            consent.setPasswordVerified(1);
            consent.setConsentTime(LocalDateTime.now());
            consent.setIpAddress(req.getIpAddress());
            consent.setDeviceInfo(req.getDeviceInfo());
            consent.setCreateTime(LocalDateTime.now());

            // OSS存证快照
            String snapshotUrl = saveSnapshot(tenantId, user, ag, consent);
            consent.setOssSnapshotUrl(snapshotUrl);

            consentMapper.insert(consent);

            log.info("企业级协议签署: tenant={}, user={}, agreement={}:{}", tenantId, user.getUsername(), code, ag.getVersion());
        }
    }

    /**
     * 员工个人确认
     */
    @Transactional
    public void consentEmployee(String ipAddress, String deviceInfo) {
        SysUser user = authService.getCurrentUser();
        if (user == null) throw new BizException(401, "未登录");

        Long tenantId = user.getTenantId();
        Agreement ag = getLatestPublished("EMPLOYEE_USAGE_POLICY");
        if (ag == null) return;

        UserConsent consent = new UserConsent();
        consent.setTenantId(tenantId);
        consent.setUserId(user.getId());
        consent.setUserRole(user.getRoleCode());
        consent.setAgreementCode("EMPLOYEE_USAGE_POLICY");
        consent.setAgreementVersion(ag.getVersion());
        consent.setAgreementId(ag.getId());
        consent.setContentHash(ag.getContentHash());
        consent.setAction("AGREE");
        consent.setConsentScope("PERSONAL");
        consent.setPasswordVerified(0);
        consent.setConsentTime(LocalDateTime.now());
        consent.setIpAddress(ipAddress);
        consent.setDeviceInfo(deviceInfo);
        consent.setCreateTime(LocalDateTime.now());
        consentMapper.insert(consent);
    }

    /**
     * 撤回可选授权（企业管理员）
     */
    @Transactional
    public void revoke(String agreementCode) {
        SysUser user = authService.getCurrentUser();
        if (user == null || (!"TENANT_ADMIN".equals(user.getRoleCode()) && !"SUPER_ADMIN".equals(user.getRoleCode()))) {
            throw new BizException(403, "仅企业管理员可撤回授权");
        }

        Agreement ag = getLatestPublished(agreementCode);
        if (ag != null && ag.getMandatory() == 1) {
            throw new BizException("强制协议不可撤回");
        }

        UserConsent consent = new UserConsent();
        consent.setTenantId(user.getTenantId());
        consent.setUserId(user.getId());
        consent.setUserRole(user.getRoleCode());
        consent.setAgreementCode(agreementCode);
        consent.setAgreementVersion(ag != null ? ag.getVersion() : "");
        consent.setAction("REVOKE");
        consent.setConsentScope("ENTERPRISE");
        consent.setPasswordVerified(1);
        consent.setConsentTime(LocalDateTime.now());
        consent.setCreateTime(LocalDateTime.now());
        consentMapper.insert(consent);
    }

    /**
     * 企业授权状态
     */
    public List<Map<String, Object>> getTenantStatus() {
        SysUser user = authService.getCurrentUser();
        Long tenantId = user != null ? user.getTenantId() : TenantContext.getTenantId();
        List<Agreement> published = agreementMapper.selectList(
                new LambdaQueryWrapper<Agreement>()
                        .eq(Agreement::getStatus, "PUBLISHED")
                        .eq(Agreement::getConsentLevel, "ENTERPRISE"));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Agreement ag : published) {
            UserConsent latest = getLatestConsent(tenantId, ag.getAgreementCode(), "ENTERPRISE");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("agreement", ag);
            item.put("consented", latest != null && "AGREE".equals(latest.getAction())
                    && ag.getVersion().equals(latest.getAgreementVersion()));
            item.put("latestConsent", latest);
            result.add(item);
        }
        return result;
    }

    /**
     * 授权历史
     */
    public List<UserConsent> getHistory() {
        SysUser user = authService.getCurrentUser();
        Long tenantId = user != null ? user.getTenantId() : TenantContext.getTenantId();
        return consentMapper.selectList(
                new LambdaQueryWrapper<UserConsent>()
                        .eq(UserConsent::getTenantId, tenantId)
                        .orderByDesc(UserConsent::getConsentTime));
    }

    /**
     * 获取协议全文（从OSS或DB）
     */
    public String getContent(String code) {
        Agreement ag = getLatestPublished(code);
        if (ag == null) return null;
        if (ag.getOssContentUrl() != null && !ag.getOssContentUrl().isEmpty()) {
            String content = ossService.download(ag.getOssContentUrl());
            if (content != null) return content;
        }
        return "协议内容请联系管理员配置（OSS地址: " + ag.getOssContentUrl() + "）";
    }

    /**
     * 协议版本列表
     */
    public List<Agreement> getVersions(String code) {
        return agreementMapper.selectList(
                new LambdaQueryWrapper<Agreement>()
                        .eq(Agreement::getAgreementCode, code)
                        .orderByDesc(Agreement::getCreateTime));
    }

    /**
     * 平台管理：发布新版本
     */
    @Transactional
    public Agreement publishNewVersion(String code, String version, String content,
                                        String summaryOfChanges, boolean requireReconsent) {
        // 归档旧版本
        List<Agreement> oldVersions = agreementMapper.selectList(
                new LambdaQueryWrapper<Agreement>()
                        .eq(Agreement::getAgreementCode, code)
                        .eq(Agreement::getStatus, "PUBLISHED"));
        for (Agreement old : oldVersions) {
            old.setStatus("ARCHIVED");
            agreementMapper.updateById(old);
        }

        // 上传到OSS
        String hash = ossService.computeHash(content);
        String ossUrl = ossService.uploadAgreement(code, version, "content.md", content);

        // 取旧版本的元信息
        Agreement template = oldVersions.isEmpty() ? null : oldVersions.get(0);

        Agreement ag = new Agreement();
        ag.setAgreementCode(code);
        ag.setAgreementName(template != null ? template.getAgreementName() : code);
        ag.setVersion(version);
        ag.setOssContentUrl(ossUrl);
        ag.setContentHash(hash);
        ag.setSummaryOfChanges(summaryOfChanges);
        ag.setEffectiveDate(LocalDate.now());
        ag.setRequireReconsent(requireReconsent ? 1 : 0);
        ag.setConsentLevel(template != null ? template.getConsentLevel() : "ENTERPRISE");
        ag.setMandatory(template != null ? template.getMandatory() : 1);
        ag.setStatus("PUBLISHED");
        ag.setPublisher("admin");
        ag.setPublishTime(LocalDateTime.now());
        ag.setCreateTime(LocalDateTime.now());
        agreementMapper.insert(ag);

        return ag;
    }

    /**
     * 全部协议列表（管理后台）
     */
    public List<Agreement> listAll() {
        return agreementMapper.selectList(
                new LambdaQueryWrapper<Agreement>().orderByAsc(Agreement::getAgreementCode).orderByDesc(Agreement::getCreateTime));
    }

    // ===== private =====

    private Agreement getLatestPublished(String code) {
        return agreementMapper.selectOne(
                new LambdaQueryWrapper<Agreement>()
                        .eq(Agreement::getAgreementCode, code)
                        .eq(Agreement::getStatus, "PUBLISHED")
                        .orderByDesc(Agreement::getCreateTime)
                        .last("LIMIT 1"));
    }

    private UserConsent getLatestConsent(Long tenantId, String code, String scope) {
        return consentMapper.selectOne(
                new LambdaQueryWrapper<UserConsent>()
                        .eq(UserConsent::getTenantId, tenantId)
                        .eq(UserConsent::getAgreementCode, code)
                        .eq(UserConsent::getConsentScope, scope)
                        .orderByDesc(UserConsent::getConsentTime)
                        .last("LIMIT 1"));
    }

    private String saveSnapshot(Long tenantId, SysUser user, Agreement ag, UserConsent consent) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("consent_id", consent.getId());
            snapshot.put("tenant_id", tenantId);
            snapshot.put("operator", Map.of(
                    "user_id", user.getId(),
                    "username", user.getUsername(),
                    "real_name", user.getRealName() != null ? user.getRealName() : "",
                    "role", user.getRoleCode()));
            snapshot.put("agreement", Map.of(
                    "code", ag.getAgreementCode(),
                    "name", ag.getAgreementName(),
                    "version", ag.getVersion(),
                    "content_hash", ag.getContentHash() != null ? ag.getContentHash() : ""));
            snapshot.put("action", "AGREE");
            snapshot.put("scope", "ENTERPRISE");
            snapshot.put("password_verified", true);
            snapshot.put("timestamp", LocalDateTime.now().toString());
            snapshot.put("ip_address", consent.getIpAddress());
            snapshot.put("device", consent.getDeviceInfo());

            String json = objectMapper.writeValueAsString(snapshot);
            String filename = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                    + "_" + ag.getAgreementCode() + "_" + ag.getVersion() + ".json";
            return ossService.uploadConsentSnapshot(tenantId, filename, json);
        } catch (Exception e) {
            log.error("OSS存证快照生成失败: {}", e.getMessage());
            return null;
        }
    }

    @Data
    public static class ConsentRequest {
        private List<String> agreementCodes;
        private String password;
        private String ipAddress;
        private String deviceInfo;
    }

    @Data
    public static class PendingAgreement {
        private Agreement agreement;
        private String type;
        private String previousVersion;
        private String message;
    }
}
