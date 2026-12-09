package com.theater.config;

import com.theater.security.AuthInterceptor;
import com.theater.security.PermissionInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：拦截器注册 + 跨域
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final PermissionInterceptor permissionInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 第一道：登录鉴权
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/auth/login",
                        "/auth/register",
                        "/plays",            // 剧目列表允许游客浏览
                        "/plays/*",          // 剧目详情允许游客浏览
                        "/sessions",         // 场次列表允许游客浏览
                        "/sessions/*",       // 场次详情允许游客浏览（此前漏配，导致游客看详情 401）
                        "/sessions/*/seats", // 座位图允许游客查看
                        "/halls",
                        "/error",
                        "/favicon.ico",
                        "/doc.html",
                        "/swagger-resources/**",
                        "/v3/api-docs/**"
                )
                .order(1);

        // 第二道：接口权限（读取 @RequirePermission 注解）
        registry.addInterceptor(permissionInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/error", "/favicon.ico")
                .order(2);
    }

    /**
     * 跨域配置
     * 开发时前端跑在 5173，后端 8080，不加这个浏览器会拦掉请求。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
