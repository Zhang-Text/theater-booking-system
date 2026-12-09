package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.Result;
import com.theater.dto.RoleAssignDTO;
import com.theater.entity.SysPermission;
import com.theater.entity.SysRole;
import com.theater.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 角色与权限接口
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "角色权限（后台）", description = "角色列表与权限分配")
public class RoleController {

    private final RoleService roleService;

    /** 角色列表 */
    @GetMapping("/roles")
    @RequirePermission("role:list")
    public Result<List<SysRole>> roles() {
        return Result.success(roleService.list());
    }

    /** 全部权限（权限分配树的数据源） */
    @GetMapping("/permissions")
    @RequirePermission("role:list")
    public Result<List<SysPermission>> permissions() {
        return Result.success(roleService.allPermissions());
    }

    /** 某角色已分配的权限ID */
    @GetMapping("/roles/{roleId}/permissions")
    @RequirePermission("role:list")
    public Result<List<Long>> rolePermissions(@PathVariable Long roleId) {
        return Result.success(roleService.permissionIdsOfRole(roleId));
    }

    /** 给角色分配权限 */
    @PostMapping("/roles/assign")
    @RequirePermission("role:assign")
    public Result<Void> assign(@RequestBody @Valid RoleAssignDTO dto) {
        roleService.assignPermissions(dto);
        return Result.success("权限分配成功，相关用户下次请求即生效", null);
    }
}
