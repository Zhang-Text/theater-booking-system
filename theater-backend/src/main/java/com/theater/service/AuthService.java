package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.theater.common.BusinessException;
import com.theater.dto.LoginDTO;
import com.theater.dto.RegisterDTO;
import com.theater.entity.SysRole;
import com.theater.entity.SysUser;
import com.theater.mapper.SysRoleMapper;
import com.theater.mapper.SysUserMapper;
import com.theater.security.JwtUtil;
import com.theater.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;

/**
 * 认证服务：登录、注册、获取当前用户信息
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 登录
     * <p>
     * 安全细节：用户名不存在和密码错误必须返回同样的提示，
     * 否则攻击者可以拿「用户名不存在」这个提示批量枚举有效账号。
     */
    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, dto.getUsername().trim()));

        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException("账号已被禁用，请联系管理员");
        }

        List<String> roles = userMapper.selectRoleCodesByUserId(user.getId());
        List<String> permissions = userMapper.selectPermissionCodesByUserId(user.getId());
        String token = jwtUtil.generateToken(user.getId(), user.getUsername());

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpireSeconds(jwtUtil.getExpireSeconds());
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoles(roles == null ? Collections.emptyList() : roles);
        vo.setPermissions(permissions == null ? Collections.emptyList() : permissions);
        return vo;
    }

    /**
     * 注册（只开放普通用户注册，不允许注册管理员）
     */
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterDTO dto) {
        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessException("两次输入的密码不一致");
        }

        String username = dto.getUsername().trim();
        Long exists = userMapper.selectCount(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BusinessException("用户名已被占用");
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname().trim() : username);
        user.setPhone(dto.getPhone());
        user.setStatus(1);
        userMapper.insert(user);

        // 注册用户统一绑定 USER 角色
        SysRole userRole = roleMapper.selectOne(
                Wrappers.<SysRole>lambdaQuery().eq(SysRole::getRoleCode, "USER"));
        if (userRole != null) {
            userMapper.insertUserRole(user.getId(), userRole.getId());
        }
        log.info("新用户注册成功: {}", username);
    }

    /** 根据用户ID组装当前登录信息，用于前端刷新页面后恢复状态 */
    public LoginVO currentUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.unauthorized("用户不存在");
        }
        LoginVO vo = new LoginVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoles(userMapper.selectRoleCodesByUserId(userId));
        vo.setPermissions(userMapper.selectPermissionCodesByUserId(userId));
        return vo;
    }
}
