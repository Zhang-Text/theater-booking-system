package com.theater.security;

import com.theater.common.BusinessException;
import com.theater.entity.SysUser;
import com.theater.mapper.SysUserMapper;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * 登录鉴权拦截器（第一道关）
 * <p>
 * 职责：验证 token 是否有效 → 加载用户信息与权限 → 写入 ThreadLocal
 * 不做权限判断，权限判断交给 PermissionInterceptor。
 * 这样单一职责，两层拦截器各管一件事。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final SysUserMapper sysUserMapper;

    @Value("${theater.jwt.header}")
    private String header;

    @Value("${theater.jwt.prefix}")
    private String prefix;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 非控制器方法（如静态资源）直接放行
        if (!(handler instanceof org.springframework.web.method.HandlerMethod)) {
            return true;
        }

        // 预检请求放行，否则跨域会失败
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = resolveToken(request);
        if (token == null || token.isEmpty()) {
            throw BusinessException.unauthorized("未登录，请先登录");
        }

        Claims claims = jwtUtil.parseToken(token);
        if (claims == null) {
            throw BusinessException.unauthorized("登录已过期，请重新登录");
        }

        Long userId = Long.valueOf(claims.get("uid").toString());
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.unauthorized("用户不存在");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw BusinessException.forbidden("账号已被禁用，请联系管理员");
        }

        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setNickname(user.getNickname());
        loginUser.setRoleCodes(sysUserMapper.selectRoleCodesByUserId(userId));
        loginUser.setPermissionCodes(sysUserMapper.selectPermissionCodesByUserId(userId));
        LoginUser.set(loginUser);
        return true;
    }

    /**
     * 从请求头取 token，兼容带 Bearer 前缀和裸 token 两种写法
     */
    private String resolveToken(HttpServletRequest request) {
        String value = request.getHeader(header);
        if (value == null || value.trim().isEmpty()) {
            // 兼容前端把 token 放 query 参数（如下载文件场景）
            value = request.getParameter("token");
        }
        if (value == null) {
            return null;
        }
        value = value.trim();
        if (value.startsWith(prefix.trim())) {
            value = value.substring(prefix.trim().length()).trim();
        }
        return value;
    }

    /**
     * 请求结束清理 ThreadLocal
     * 不清理的话，Tomcat 线程池复用线程时会把上一个请求的用户身份带给下一个请求，
     * 这是非常典型的越权漏洞来源。
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        LoginUser.clear();
    }

    /** 给 Service 层用的小工具：拿当前登录用户的全量信息 */
    public static List<String> currentPermissions() {
        LoginUser user = LoginUser.get();
        return user == null ? null : user.getPermissionCodes();
    }
}
