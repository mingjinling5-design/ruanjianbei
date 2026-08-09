package com.it.g.aifix.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StartupSafetyCheckTest {

    @Test
    void prodRejectsUnsafeDefaultsWithoutSecretValues() {
        MockEnvironment environment = prodEnvironment()
                .withProperty("spring.datasource.password", "123456")
                .withProperty("aifix.demo-data.enabled", "true");

        StartupSafetyCheck check = new StartupSafetyCheck(
                environment,
                new JwtProperties("please-change-this-secret-before-production", 24L),
                qwenAiProperties(""),
                new QwenProperties("", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen3.6-flash",
                        "qwen3-omni-flash", "qwen-vl-plus", "qwen-image-edit-plus", "text-embedding-v4",
                        "qwen3-rerank", "https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank", 5, 0),
                new MilvusProperties("", "localhost", 19530, "", "default", "chunks", "images", "aifix_knowledge_images_visual_1024", true, 1000L, 1000L)
        );

        assertThatThrownBy(check::validate)
                .isInstanceOf(IllegalStateException.class)
                .satisfies(exception -> {
                    String message = exception.getMessage();
                    assertThat(message).contains(
                            "AIFIX_JWT_SECRET",
                            "MYSQL_PASSWORD/spring.datasource.password",
                            "AIFIX_DEMO_DATA_ENABLED",
                            "DASHSCOPE_API_KEY",
                            "MILVUS_URI",
                            "MILVUS_TOKEN"
                    );
                    assertThat(message).doesNotContain(
                            "123456",
                            "please-change-this-secret-before-production"
                    );
                });
    }

    @Test
    void aifixEnvProdEnablesCheck() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("AIFIX_ENV", "prod")
                .withProperty("spring.datasource.password", "aifix123")
                .withProperty("aifix.demo-data.enabled", "false");

        StartupSafetyCheck check = new StartupSafetyCheck(
                environment,
                new JwtProperties("safe-jwt-secret-for-prod-tests", 24L),
                qwenAiProperties("dashscope-test-key"),
                safeQwenProperties(),
                safeMilvusProperties()
        );

        assertThatThrownBy(check::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MYSQL_PASSWORD/spring.datasource.password");
    }

    @Test
    void developmentKeepsCompatibilityWithDefaultValues() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.password", "123456")
                .withProperty("aifix.demo-data.enabled", "true");

        StartupSafetyCheck check = new StartupSafetyCheck(
                environment,
                new JwtProperties("please-change-this-secret-before-production", 24L),
                qwenAiProperties(""),
                safeQwenProperties(),
                new MilvusProperties("", "localhost", 19530, "", "default", "chunks", "images", "aifix_knowledge_images_visual_1024", true, 1000L, 1000L)
        );

        assertThatCode(check::validate).doesNotThrowAnyException();
    }

    @Test
    void prodAcceptsSafeQwenAndMilvusConfiguration() {
        StartupSafetyCheck check = new StartupSafetyCheck(
                prodEnvironment()
                        .withProperty("spring.datasource.password", "prod-db-password")
                        .withProperty("aifix.demo-data.enabled", "false"),
                new JwtProperties("safe-jwt-secret-for-prod-tests", 24L),
                qwenAiProperties("dashscope-test-key"),
                safeQwenProperties(),
                safeMilvusProperties()
        );

        assertThatCode(check::validate).doesNotThrowAnyException();
    }

    @Test
    void prodRejectsDevAuthEndpoint() {
        StartupSafetyCheck check = new StartupSafetyCheck(
                prodEnvironment()
                        .withProperty("spring.datasource.password", "prod-db-password")
                        .withProperty("aifix.demo-data.enabled", "false")
                        .withProperty("aifix.dev-auth.enabled", "true"),
                new JwtProperties("safe-jwt-secret-for-prod-tests", 24L),
                qwenAiProperties("dashscope-test-key"),
                safeQwenProperties(),
                safeMilvusProperties()
        );

        assertThatThrownBy(check::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AIFIX_DEV_AUTH_ENABLED");
    }

    @Test
    void prodRejectsPublicApiDocsAndWildcardCors() {
        StartupSafetyCheck check = new StartupSafetyCheck(
                prodEnvironment()
                        .withProperty("spring.datasource.password", "prod-db-password")
                        .withProperty("aifix.demo-data.enabled", "false")
                        .withProperty("springdoc.api-docs.enabled", "true")
                        .withProperty("aifix.cors.allowed-origins", "*"),
                new JwtProperties("safe-jwt-secret-for-prod-tests", 24L),
                qwenAiProperties("dashscope-test-key"),
                safeQwenProperties(),
                safeMilvusProperties()
        );

        assertThatThrownBy(check::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AIFIX_API_DOCS_ENABLED")
                .hasMessageContaining("AIFIX_CORS_ALLOWED_ORIGINS");
    }

    @Test
    void prodAllowsMissingAiKeysWhenCapabilitiesAreDisabled() {
        StartupSafetyCheck check = new StartupSafetyCheck(
                prodEnvironment()
                        .withProperty("spring.datasource.password", "prod-db-password")
                        .withProperty("aifix.demo-data.enabled", "false"),
                new JwtProperties("safe-jwt-secret-for-prod-tests", 24L),
                disabledAiProperties(),
                new QwenProperties("", "", "", "", "", "", "", "", "", 5, 0),
                new MilvusProperties("", "localhost", 19530, "", "default", "chunks", "images", "aifix_knowledge_images_visual_1024", true, 1000L, 1000L)
        );

        assertThatCode(check::validate).doesNotThrowAnyException();
    }

    private MockEnvironment prodEnvironment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        return environment;
    }

    private AiProperties qwenAiProperties(String apiKey) {
        AiProperties.Capability qwen = capability("qwen");
        return new AiProperties(
                "qwen",
                qwen,
                qwen,
                qwen,
                new AiProperties.Capability("qwen", "none", "qwen-vl-plus", null, 20, null, null, null),
                qwen,
                qwen,
                qwen,
                new AiProperties.Providers(
                        new AiProperties.QwenProvider(apiKey, "https://dashscope.aliyuncs.com/compatible-mode/v1", 5, 0),
                        null,
                        null,
                        null
                )
        );
    }

    private AiProperties disabledAiProperties() {
        AiProperties.Capability none = capability("none");
        return new AiProperties(
                "none",
                none,
                none,
                none,
                new AiProperties.Capability("none", "none", null, null, 0, null, null, null),
                none,
                none,
                none,
                new AiProperties.Providers(null, null, null, null)
        );
    }

    private AiProperties.Capability capability(String provider) {
        return new AiProperties.Capability(provider, null, null, null, null, null, null, null);
    }

    private QwenProperties safeQwenProperties() {
        return new QwenProperties("dashscope-test-key", "https://dashscope.aliyuncs.com/compatible-mode/v1",
                "qwen3.6-flash", "qwen3-omni-flash", "qwen-vl-plus", "qwen-image-edit-plus",
                "text-embedding-v4", "qwen3-rerank",
                "https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank", 5, 0);
    }

    private MilvusProperties safeMilvusProperties() {
        return new MilvusProperties("https://example-milvus.invalid", "localhost", 19530,
                "milvus-test-token", "default", "chunks", "images", "aifix_knowledge_images_visual_1024", true, 1000L, 1000L);
    }
}


