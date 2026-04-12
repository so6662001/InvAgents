package com.steelai.service.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.exception.BizException;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.SysRole;
import com.steelai.domain.entity.SysUser;
import com.steelai.domain.mapper.SysRoleMapper;
import com.steelai.domain.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;

    public Map<String, Object> login(String username, String password) {
        SysUser user = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, username));
        if (user == null) throw new BizException(401, "用户不存在");
        if (user.getStatus() != 1) throw new BizException(401, "账号已禁用");

        // Simplified password check (production should use BCrypt)
        if (!checkPassword(password, user.getPassword())) {
            throw new BizException(401, "密码错误");
        }

        StpUtil.login(user.getId());
        StpUtil.getSession().set("user", user);
        StpUtil.getSession().set("tenantId", user.getTenantId());

        user.setLastLoginTime(LocalDateTime.now());
        userMapper.updateById(user);

        List<String> perms = getUserPermissions(user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", StpUtil.getTokenValue());
        result.put("userId", user.getId());
        result.put("username", user.getUsername());
        result.put("realName", user.getRealName());
        result.put("roleCode", user.getRoleCode());
        result.put("tenantId", user.getTenantId());
        result.put("permissions", perms);
        return result;
    }

    public void logout() {
        StpUtil.logout();
    }

    public SysUser getCurrentUser() {
        if (!StpUtil.isLogin()) return null;
        return (SysUser) StpUtil.getSession().get("user");
    }

    public Long getCurrentTenantId() {
        if (!StpUtil.isLogin()) return null;
        Object tid = StpUtil.getSession().get("tenantId");
        return tid != null ? (Long) tid : null;
    }

    @org.springframework.cache.annotation.Cacheable(value = "user_perms", key = "#user.id", unless = "#result.isEmpty()")
    public List<String> getUserPermissions(SysUser user) {
        SysRole role = roleMapper.selectOne(
                new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getRoleCode, user.getRoleCode()));
        if (role == null || role.getPermissions() == null) return Collections.emptyList();

        if ("*".equals(role.getPermissions())) {
            return List.of("*");
        }

        return Arrays.stream(role.getPermissions().split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public boolean hasPermission(String permCode) {
        SysUser user = getCurrentUser();
        if (user == null) return false;
        List<String> perms = getUserPermissions(user);
        if (perms.contains("*")) return true;

        for (String p : perms) {
            if (p.equals(permCode)) return true;
            if (p.endsWith(":*")) {
                String module = p.substring(0, p.indexOf(":"));
                if (permCode.startsWith(module + ":")) return true;
            }
        }
        return false;
    }

    public List<SysUser> listUsers() {
        SysUser current = getCurrentUser();
        if (current == null) return Collections.emptyList();
        if (current.getTenantId() == 0) {
            return userMapper.selectList(new LambdaQueryWrapper<SysUser>().orderByDesc(SysUser::getCreateTime));
        }
        return userMapper.selectList(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getTenantId, current.getTenantId())
                        .orderByDesc(SysUser::getCreateTime));
    }

    public void createUser(SysUser user) {
        SysUser current = getCurrentUser();
        if (current != null && current.getTenantId() > 0) {
            user.setTenantId(current.getTenantId());
        }
        user.setPassword(encryptPassword(user.getPassword()));
        user.setStatus(1);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.insert(user);
    }

    public void toggleUserStatus(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user != null) {
            user.setStatus(user.getStatus() == 1 ? 0 : 1);
            user.setUpdateTime(LocalDateTime.now());
            userMapper.updateById(user);
        }
    }

    public List<SysRole> listRoles() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
    }

    private boolean checkPassword(String raw, String encoded) {
        // Simplified: in production use BCryptPasswordEncoder.matches()
        if (encoded.startsWith("$2a$")) {
            try {
                return org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
                        .class.getName() != null && new org.springframework.security.crypto.bcrypt
                        .BCryptPasswordEncoder().matches(raw, encoded);
            } catch (Exception e) {
                return raw.equals(encoded);
            }
        }
        return raw.equals(encoded);
    }

    private String encryptPassword(String raw) {
        try {
            return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(raw);
        } catch (Exception e) {
            return raw;
        }
    }
}
