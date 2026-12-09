package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.theater.common.BusinessException;
import com.theater.common.PageResult;
import com.theater.dto.UserSaveDTO;
import com.theater.entity.SysRole;
import com.theater.entity.SysUser;
import com.theater.mapper.SysRoleMapper;
import com.theater.mapper.SysUserMapper;
import com.theater.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 后台用户管理
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;

    public PageResult<SysUser> page(int pageNum, int pageSize, String keyword, Integer status) {
        Page<SysUser> page = new Page<>(pageNum, pageSize);
        Page<SysUser> result = userMapper.selectPage(page,
                Wrappers.<SysUser>lambdaQuery()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(SysUser::getUsername, keyword)
                                .or().like(SysUser::getNickname, keyword)
                                .or().like(SysUser::getPhone, keyword))
                        .eq(status != null, SysUser::getStatus, status)
                        .orderByDesc(SysUser::getId));
        // 填充角色名称，列表页要展示
        result.getRecords().forEach(u ->
                u.setRoleNames(userMapper.selectRoleNamesByUserId(u.getId())));
        return PageResult.of(result);
    }

    @Transactional(rollbackFor = Exception.class)
    public void create(UserSaveDTO dto) {
        Long exists = userMapper.selectCount(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, dto.getUsername().trim()));
        if (exists != null && exists > 0) {
            throw new BusinessException("用户名已存在");
        }
        if (!StringUtils.hasText(dto.getPassword())) {
            throw new BusinessException("请设置初始密码");
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname() : dto.getUsername());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        userMapper.insert(user);

        bindRoles(user.getId(), dto.getRoleIds());
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(UserSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("缺少用户ID");
        }
        SysUser exists = userMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BusinessException("用户不存在");
        }

        SysUser user = new SysUser();
        user.setId(dto.getId());
        user.setNickname(dto.getNickname());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setStatus(dto.getStatus());
        // 密码留空表示不修改
        if (StringUtils.hasText(dto.getPassword())) {
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        userMapper.updateById(user);

        if (dto.getRoleIds() != null) {
            userMapper.deleteUserRoles(dto.getId());
            bindRoles(dto.getId(), dto.getRoleIds());
        }
    }

    /**
     * 删除用户（逻辑删除）
     * 两条保护：不能删自己，不能删超级管理员账号
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        if (id.equals(LoginUser.currentUserId())) {
            throw new BusinessException("不能删除当前登录账号");
        }
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        List<String> roles = userMapper.selectRoleCodesByUserId(id);
        if (roles != null && roles.contains("SUPER_ADMIN")) {
            throw new BusinessException("不能删除超级管理员账号");
        }
        userMapper.deleteUserRoles(id);
        userMapper.deleteById(id);
    }

    /** 重置密码为 123456 */
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setPassword(passwordEncoder.encode("123456"));
        userMapper.updateById(user);
    }

    private void bindRoles(Long userId, List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            // 没指定角色时默认给普通用户角色
            SysRole userRole = roleMapper.selectOne(
                    Wrappers.<SysRole>lambdaQuery().eq(SysRole::getRoleCode, "USER"));
            if (userRole != null) {
                userMapper.insertUserRole(userId, userRole.getId());
            }
            return;
        }
        for (Long roleId : roleIds) {
            userMapper.insertUserRole(userId, roleId);
        }
    }
}
