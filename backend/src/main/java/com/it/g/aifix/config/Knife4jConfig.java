package com.it.g.aifix.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Knife4jConfig {

    private static final String SECURITY_SCHEME_NAME = "Authorization";

    /**
     * 配置 Knife4j / OpenAPI 的基础信息与全局 JWT 鉴权请求头。
     */
    @Bean
    public OpenAPI aifixOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Aifix Backend API")
                        .description("Aifix MVP backend interface contract documentation")
                        .version("v1.0.0")
                        .contact(new Contact().name("Aifix Backend Team")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components().addSecuritySchemes(
                        SECURITY_SCHEME_NAME,
                        new SecurityScheme()
                                .name("Authorization")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .in(SecurityScheme.In.HEADER)
                                .description("JWT access token. Example: Bearer eyJhbGciOiJIUzI1NiJ9...")
                ));
    }

    /**
     * 配置默认接口分组，仅扫描 controller 包下的 /api 接口。
     */
    @Bean
    public GroupedOpenApi defaultApiGroup() {
        return GroupedOpenApi.builder()
                .group("default")
                .packagesToScan("com.it.g.aifix.controller")
                .pathsToMatch("/api/**")
                .build();
    }
}
