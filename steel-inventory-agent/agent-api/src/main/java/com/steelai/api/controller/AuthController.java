package com.steelai.api.controller;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.model.R;
import com.steelai.domain.entity.SysRole;
import com.steelai.domain.entity.SysUser;
import com.steelai.service.auth.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "认证与用户管理")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody LoginDTO dto) {
        return R.ok(authService.login(dto.getUsername(), dto.getPassword()));
    }

    @Operation(summary = "登出")
    @PostMapping("/logout")
    public R<Void> logout() {
        authService.logout();
        return R.ok();
    }

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/me")
    public R<Map<String, Object>> me() {
        SysUser user = authService.getCurrentUser();
        if (user == null) return R.fail(401, "未登录");
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("userId", user.getId());
        result.put("username", user.getUsername());
        result.put("realName", user.getRealName());
        result.put("roleCode", user.getRoleCode());
        result.put("tenantId", user.getTenantId());
        result.put("permissions", authService.getUserPermissions(user));
        return R.ok(result);
    }

    @Operation(summary = "用户列表")
    @GetMapping("/users")
    public R<List<SysUser>> users() {
        return R.ok(authService.listUsers());
    }

    @Operation(summary = "创建用户")
    @PostMapping("/users")
    @RequirePermission("tenant:edit")
    public R<Void> createUser(@RequestBody SysUser user) {
        authService.createUser(user);
        return R.ok();
    }

    @Operation(summary = "启停用户")
    @PostMapping("/users/{id}/toggle")
    @RequirePermission("tenant:edit")
    public R<Void> toggleUser(@PathVariable Long id) {
        authService.toggleUserStatus(id);
        return R.ok();
    }

    @Operation(summary = "角色列表")
    @GetMapping("/roles")
    public R<List<SysRole>> roles() {
        return R.ok(authService.listRoles());
    }

    @Data
    public static class LoginDTO {
        private String username;
        private String password;
    }
}
