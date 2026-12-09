package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.theater.common.BusinessException;
import com.theater.dto.LoginDTO;
import com.theater.dto.PasswordUpdateDTO;
import com.theater.dto.ProfileUpdateDTO;
import com.theater.dto.RegisterDTO;
import com.theater.entity.SysRole;
import com.theater.entity.SysUser;
import com.theater.mapper.SysRoleMapper;
import com.theater.mapper.SysUserMapper;
import com.theater.mapper.TheaterOrderMapper;
import com.theater.security.JwtUtil;
import com.theater.vo.LoginVO;
import com.theater.vo.ProfileVO;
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
    private final TheaterOrderMapper orderMapper;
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
        vo.setAvatar(user.getAvatar());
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
        vo.setAvatar(user.getAvatar());
        vo.setRoles(userMapper.selectRoleCodesByUserId(userId));
        vo.setPermissions(userMapper.selectPermissionCodesByUserId(userId));
        return vo;
    }

    // ==================== 个人中心 ====================

    /**
     * 个人中心信息
     * <p>
     * 用户ID 一律来自 JWT，不接受前端传参，否则就是标准的水平越权。
     */
    public ProfileVO profile(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.unauthorized("用户不存在或已注销");
        }

        ProfileVO vo = new ProfileVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setCreateTime(user.getCreateTime());
        vo.setRoles(userMapper.selectRoleCodesByUserId(userId));
        vo.setRoleNames(userMapper.selectRoleNamesByUserId(userId));

        Long count = orderMapper.countPaidByUser(userId);
        vo.setOrderCount(count == null ? 0L : count);
        java.math.BigDecimal spent = orderMapper.sumPaidAmountByUser(userId);
        vo.setTotalSpent(spent == null ? java.math.BigDecimal.ZERO : spent);
        return vo;
    }

    /**
     * 修改个人资料（昵称 / 手机 / 邮箱 / 头像）
     * <p>
     * 只更新 DTO 里有的字段，用户名、状态、角色一概不碰。
     */
    @Transactional(rollbackFor = Exception.class)
    public ProfileVO updateProfile(Long userId, ProfileUpdateDTO dto) {
        SysUser exists = userMapper.selectById(userId);
        if (exists == null) {
            throw BusinessException.unauthorized("用户不存在或已注销");
        }

        SysUser update = new SysUser();
        update.setId(userId);
        // 昵称留空表示不改；填了才覆盖，且去掉首尾空格
        if (StringUtils.hasText(dto.getNickname())) {
            update.setNickname(dto.getNickname().trim());
        }
        update.setPhone(dto.getPhone());
        update.setEmail(dto.getEmail());
        update.setAvatar(dto.getAvatar());
        userMapper.updateById(update);

        log.info("用户资料已更新 userId={}", userId);
        return profile(userId);
    }

    /**
     * 修改密码
     * <p>
     * 三条校验：
     * 1. 旧密码必须对（防止 token 泄露后被人直接改密码接管账号）
     * 2. 新密码两次一致
     * 3. 新密码不能和旧密码相同
     * <p>
     * 改完不会让已签发的 JWT 立即失效（JWT 无状态，服务端没有会话可注销）。
     * 前端拿到成功响应后主动清 token 重新登录，用这个约定覆盖掉这个缺口。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, PasswordUpdateDTO dto) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.unauthorized("用户不存在或已注销");
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (!dto.getNewPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessException("两次输入的新密码不一致");
        }
        if (dto.getNewPassword().equals(dto.getOldPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }

        SysUser update = new SysUser();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(update);
        log.info("用户修改密码成功 userId={}", userId);
    }
}
