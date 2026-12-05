package com.sugarjar.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档：启动后打开 http://localhost:8080/swagger-ui.html
 * 先调「获取验证码」和「登录」拿到 accessToken，点右上角 Authorize 粘贴即可调试需要登录的接口。
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI sugarJarOpenApi() {
        return new OpenAPI()
                .info(new Info().title("SugarJar API").version("0.1.0")
                        .description("情侣共同记账 · 后端接口"))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    public GroupedOpenApi appApi() {
        return GroupedOpenApi.builder().group("1-app").displayName("用户端").pathsToMatch("/api/**").build();
    }

    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder().group("2-admin").displayName("管理后台").pathsToMatch("/admin/**").build();
    }
}
