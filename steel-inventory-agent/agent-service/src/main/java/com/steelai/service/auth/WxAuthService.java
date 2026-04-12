package com.steelai.service.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.domain.entity.SysUser;
import com.steelai.domain.mapper.SysUserMapper;
import com.steelai.service.growth.ShareService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 微信扫码登录服务
 * 对接微信开放平台OAuth2.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxAuthService {

    @Value("${wx.open.app-id:}")
    private String appId;

    @Value("${wx.open.app-secret:}")
    private String appSecret;

    @Value("${wx.open.redirect-uri:}")
    private String redirectUri;

    private final SysUserMapper userMapper;
    private final ShareService shareService;
    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 生成微信授权URL（前端跳转用）
     */
    public String getAuthUrl(String state) {
        return String.format(
                "https://open.weixin.qq.com/connect/qrconnect?appid=%s&redirect_uri=%s&response_type=code&scope=snsapi_login&state=%s#wechat_redirect",
                appId, java.net.URLEncoder.encode(redirectUri, java.nio.charset.StandardCharsets.UTF_8), state);
    }

    /**
     * 微信回调处理：code换token → 获取用户信息 → 登录或注册
     */
    @SuppressWarnings("unchecked")
    public WxLoginResult handleCallback(String code, String shareCode) {
        // Step 1: code换access_token
        String tokenUrl = String.format(
                "https://api.weixin.qq.com/sns/oauth2/access_token?appid=%s&secret=%s&code=%s&grant_type=authorization_code",
                appId, appSecret, code);

        Map<String, Object> tokenResp;
        try {
            tokenResp = restTemplate.getForObject(tokenUrl, Map.class);
        } catch (Exception e) {
            log.error("微信token获取失败: {}", e.getMessage());
            return WxLoginResult.fail("微信授权失败");
        }

        if (tokenResp == null || tokenResp.containsKey("errcode")) {
            log.error("微信token错误: {}", tokenResp);
            return WxLoginResult.fail("微信授权码无效");
        }

        String accessToken = (String) tokenResp.get("access_token");
        String openid = (String) tokenResp.get("openid");
        String unionid = (String) tokenResp.get("unionid");

        // Step 2: 获取用户信息
        String userUrl = String.format(
                "https://api.weixin.qq.com/sns/userinfo?access_token=%s&openid=%s&lang=zh_CN",
                accessToken, openid);

        Map<String, Object> wxUser;
        try {
            wxUser = restTemplate.getForObject(userUrl, Map.class);
        } catch (Exception e) {
            log.error("微信用户信息获取失败: {}", e.getMessage());
            wxUser = new HashMap<>();
        }

        String nickname = wxUser != null ? (String) wxUser.getOrDefault("nickname", "") : "";
        String avatar = wxUser != null ? (String) wxUser.getOrDefault("headimgurl", "") : "";

        // Step 3: 查找本地用户
        SysUser existingUser = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getWxOpenid, openid));

        if (existingUser != null) {
            // 已绑定：直接登录
            existingUser.setWxNickname(nickname);
            existingUser.setWxAvatar(avatar);
            existingUser.setLastLoginTime(LocalDateTime.now());
            userMapper.updateById(existingUser);

            StpUtil.login(existingUser.getId());
            StpUtil.getSession().set("user", existingUser);
            StpUtil.getSession().set("tenantId", existingUser.getTenantId());

            return WxLoginResult.success(existingUser, StpUtil.getTokenValue(), false);
        }

        // Step 4: 新用户注册
        SysUser newUser = new SysUser();
        newUser.setTenantId(0L);
        newUser.setUsername("wx_" + openid.substring(0, Math.min(openid.length(), 16)));
        newUser.setPassword("");
        newUser.setRealName(nickname);
        newUser.setWxOpenid(openid);
        newUser.setWxUnionid(unionid);
        newUser.setWxNickname(nickname);
        newUser.setWxAvatar(avatar);
        newUser.setRoleCode("TENANT_ADMIN");
        newUser.setStatus(1);
        newUser.setLastLoginTime(LocalDateTime.now());
        newUser.setCreateTime(LocalDateTime.now());
        newUser.setUpdateTime(LocalDateTime.now());
        userMapper.insert(newUser);

        StpUtil.login(newUser.getId());
        StpUtil.getSession().set("user", newUser);
        StpUtil.getSession().set("tenantId", newUser.getTenantId());

        // Step 5: 关联分享码（双方送积分）
        if (shareCode != null && !shareCode.isEmpty()) {
            try {
                shareService.onInviteeRegistered(shareCode, newUser.getId(), newUser.getTenantId());
            } catch (Exception e) {
                log.warn("分享积分发放失败: {}", e.getMessage());
            }
        }

        return WxLoginResult.success(newUser, StpUtil.getTokenValue(), true);
    }

    public boolean isConfigured() {
        return appId != null && !appId.isEmpty() && appSecret != null && !appSecret.isEmpty();
    }

    @Data
    public static class WxLoginResult {
        private boolean success;
        private String message;
        private String token;
        private Long userId;
        private String username;
        private String nickname;
        private String avatar;
        private String roleCode;
        private Long tenantId;
        private boolean newUser;

        static WxLoginResult success(SysUser user, String token, boolean isNew) {
            WxLoginResult r = new WxLoginResult();
            r.setSuccess(true);
            r.setToken(token);
            r.setUserId(user.getId());
            r.setUsername(user.getUsername());
            r.setNickname(user.getWxNickname());
            r.setAvatar(user.getWxAvatar());
            r.setRoleCode(user.getRoleCode());
            r.setTenantId(user.getTenantId());
            r.setNewUser(isNew);
            return r;
        }

        static WxLoginResult fail(String msg) {
            WxLoginResult r = new WxLoginResult();
            r.setSuccess(false);
            r.setMessage(msg);
            return r;
        }
    }
}
