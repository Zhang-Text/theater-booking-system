package com.theater.annotation;

import java.lang.annotation.*;

/**
 * 接口权限注解
 * <p>
 * 用法：@RequirePermission("play:add")
 * 由 PermissionInterceptor 在请求进入 Controller 之前校验。
 * 没有加这个注解的接口只要求「已登录」，不校验具体权限。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {

    /** 需要的权限码，例如 play:add；多个时要求全部满足 */
    String[] value();
}
