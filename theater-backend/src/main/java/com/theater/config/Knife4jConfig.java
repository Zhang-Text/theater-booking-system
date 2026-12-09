package com.theater.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档配置（Knife4j / OpenAPI 3）
 * <p>
 * 访问地址：http://localhost:8080/api/doc.html
 * （注意带 context-path /api，直接访问 /doc.html 会 404）
 * <p>
 * 为什么要配 Bearer 安全方案：
 * 本项目除了剧目浏览、场次查询之外都要 JWT。文档里手动填一次 token，
 * 后面所有接口都能直接「调试」，不用再拿 Postman 一个个贴 Authorization 头。
 */
@Configuration
public class Knife4jConfig {

    /** 安全方案名称，与 addSecurityItem 里引用的名字必须一致 */
    private static final String SECURITY_SCHEME_NAME = "Authorization";

    /** 控制器包路径，分组扫描用 */
    private static final String CONTROLLER_PACKAGE = "com.theater.controller";

    @Bean
    public OpenAPI theaterOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("星光剧院票务系统 · 接口文档")
                        .description("基于 Spring Boot + MyBatis-Plus + JWT + RBAC 的剧院票务管理系统。\n\n"
                                + "**使用方式**：先调用 `/auth/login` 拿到 token（管理员 admin/123456，"
                                + "普通用户 user/123456），点右上角「Authorize」填入 token，"
                                + "之后即可直接调试需要登录的接口。\n\n"
                                + "**权限说明**：标注了权限码的接口由 `@RequirePermission` 拦截，"
                                + "普通用户调用会返回 403 —— 这是 RBAC 的预期行为，不是接口故障。")
                        .version("1.0.0")
                        .contact(new Contact().name("张亚通")))
                // 全局声明 Authorization 头，文档页会出现「Authorize」按钮
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME_NAME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .in(SecurityScheme.In.HEADER)
                                .name(SECURITY_SCHEME_NAME)
                                .description("登录接口返回的 token，直接粘贴，不用加 Bearer 前缀")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }

    /**
     * 分组：把「前台」和「后台」分开
     * <p>
     * 好处是答辩演示时界面清爽 —— 面试官不用在一堆 admin 接口里找购票接口。
     */
    @Bean
    public GroupedOpenApi frontApi() {
        return GroupedOpenApi.builder()
                .group("1-前台购票")
                // packagesToScan 必须给：Knife4j 的 addOrderExtension 会对每个分组
                // 取 packagesToScan 后 flatMap，为 null 会直接 NPE，导致整个文档接口 500
                .packagesToScan(CONTROLLER_PACKAGE)
                .pathsToMatch("/plays/**", "/sessions/**", "/orders/**", "/halls",
                        "/auth/**", "/upload/**")
                .pathsToExclude("/orders/admin/**")
                .build();
    }

    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder()
                .group("2-后台管理")
                .packagesToScan(CONTROLLER_PACKAGE)
                .pathsToMatch("/admin/**", "/orders/admin/**")
                .build();
    }

    /** 全部接口，便于一次性检索 */
    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder()
                .group("0-全部接口")
                .packagesToScan(CONTROLLER_PACKAGE)
                .pathsToMatch("/**")
                .build();
    }
}
