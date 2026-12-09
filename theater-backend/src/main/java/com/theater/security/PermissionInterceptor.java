package com.theater.security;

import com.theater.annotation.RequirePermission;
import com.theater.common.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;

/**
 * 权限校验拦截器（第二道关）—— RBAC 的落地位置
 * <p>
 * 为什么用 Interceptor 而不是 Filter？
 * 因为 Filter 运行在 DispatcherServlet 之前，拿不到 HandlerMethod，
 * 也就读不到方法上的 @RequirePermission 注解。
 * Interceptor 能拿到 HandlerMethod，才能取出注解里的权限码做比对。
 * <p>
 * 这一层只解决「垂直越权」：普通用户不能调用管理员接口。
 * 「水平越权」—— 用户 A 查看用户 B 的订单 —— RBAC 管不了，
 * 必须在业务层拼 user_id = 当前登录用户，见 OrderService。
 */
@Component
public class PermissionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        HandlerMethod handlerMethod = (HandlerMethod) handler;

        // 方法上的注解优先，其次看类上的
        RequirePermission annotation = handlerMethod.getMethodAnnotation(RequirePermission.class);
        if (annotation == null) {
            annotation = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
        }
        // 没有注解说明只要求登录，AuthInterceptor 已经校验过了
        if (annotation == null) {
            return true;
        }

        LoginUser loginUser = LoginUser.get();
        if (loginUser == null) {
            throw BusinessException.unauthorized("未登录，请先登录");
        }

        // 超级管理员放行一切
        if (loginUser.isSuperAdmin()) {
            return true;
        }

        List<String> owned = loginUser.getPermissionCodes();
        if (owned == null || owned.isEmpty()) {
            throw BusinessException.forbidden("暂无该操作权限");
        }

        for (String required : annotation.value()) {
            if (!StringUtils.hasText(required)) {
                continue;
            }
            if (!owned.contains(required)) {
                throw BusinessException.forbidden("缺少权限：" + required);
            }
        }
        return true;
    }

    /** 供调试时打印当前请求需要的权限 */
    public static String describe(String[] perms) {
        return Arrays.toString(perms);
    }
}
