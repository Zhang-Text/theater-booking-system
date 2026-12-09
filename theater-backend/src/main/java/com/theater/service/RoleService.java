package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.theater.common.BusinessException;
import com.theater.dto.RoleAssignDTO;
import com.theater.entity.SysPermission;
import com.theater.entity.SysRole;
import com.theater.mapper.SysPermissionMapper;
import com.theater.mapper.SysRoleMapper;
import com.theater.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 角色与权限管理
 */
@Service
@RequiredArgsConstructor
public class RoleService {

    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserMapper userMapper;

    public List<SysRole> list() {
        return roleMapper.selectList(
                Wrappers.<SysRole>lambdaQuery().orderByAsc(SysRole::getId));
    }

    /** 全部权限，前端渲染权限分配树 */
    public List<SysPermission> allPermissions() {
        return permissionMapper.selectList(
                Wrappers.<SysPermission>lambdaQuery()
                        .orderByAsc(SysPermission::getParentId)
                        .orderByAsc(SysPermission::getSort));
    }

    public List<Long> permissionIdsOfRole(Long roleId) {
        return userMapper.selectPermissionIdsByRoleId(roleId);
    }

    /**
     * 重新分配角色权限
     * 策略：先删后插（全量覆盖），比做差集更新简单且不易出错
     */
    @Transactional(rollbackFor = Exception.class)
    public void assignPermissions(RoleAssignDTO dto) {
        SysRole role = roleMapper.selectById(dto.getRoleId());
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        // 超级管理员权限固定为全部，不允许被改小，否则会把自己锁死
        if ("SUPER_ADMIN".equals(role.getRoleCode())) {
            throw new BusinessException("超级管理员拥有全部权限，无需也不允许修改");
        }

        roleMapper.deleteRolePermissions(dto.getRoleId());
        if (dto.getPermissionIds() != null) {
            for (Long pid : dto.getPermissionIds()) {
                roleMapper.insertRolePermission(dto.getRoleId(), pid);
            }
        }
    }
}
