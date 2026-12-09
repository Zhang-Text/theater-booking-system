package com.theater.config;

import com.theater.security.AuthInterceptor;
import com.theater.security.PermissionInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web MVC 配置：拦截器注册 + 跨域 + 上传目录的静态资源映射
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final PermissionInterceptor permissionInterceptor;

    /** 本地上传根目录，与 UploadController 共用同一个配置项，避免两处写死后对不上 */
    @Value("${theater.upload.path:./uploads}")
    private String uploadPath;

    /** 对外访问前缀，例如 /files/202612/xxx.jpg */
    @Value("${theater.upload.url-prefix:/files}")
    private String urlPrefix;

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
                        "/sessions/*",       // 场次详情允许游客浏览
                        "/sessions/*/seats", // 座位图允许游客查看
                        "/halls",
                        urlPrefix + "/**",    // 上传的海报图片，前台游客也要能看
                        "/error",
                        "/favicon.ico",
                        // ---- 接口文档相关（否则打开 doc.html 会被 401 挡住）----
                        "/doc.html",
                        "/webjars/**",        // Knife4j 的静态资源
                        "/swagger-ui/**",
                        "/swagger-ui.html",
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
     * 静态资源映射：把磁盘上的 uploads 目录暴露成 /files/** 的 URL
     * <p>
     * 上传接口只返回相对路径 /files/202612/xxx.jpg，真正的文件读盘由这里负责。
     * 用 toUri() 转成 file:/// 形式，Windows 的盘符和空格路径都能正确处理，
     * 不能手拼 "file:" + path，否则中文/空格路径会 404。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Paths.get(uploadPath).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler(urlPrefix + "/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/");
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
