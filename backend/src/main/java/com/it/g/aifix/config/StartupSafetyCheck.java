package com.it.g.aifix.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StartupSafetyCheck implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupSafetyCheck.class);
    private static final Set<String> DEFAULT_JWT_SECRETS = Set.of(
            "please-change-this-secret-before-production",
            "please-change-this-jwt-secret",
            "change-this-secret",
            "test-secret",
            "test-secret-for-context-load-only"
    );
    private static final Set<String> DEFAULT_DATABASE_PASSWORDS = Set.of(
            "123456",
            "root",
            "aifix123",
            "password",
            "admin",
            "mysql"
    );

    private final Environment environment;
    private final JwtProperties jwtProperties;
    private final AiProperties aiProperties;
    private final QwenProperties qwenProperties;
    private final MilvusProperties milvusProperties;

    public StartupSafetyCheck(
            Environment environment,
            JwtProperties jwtProperties,
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            MilvusProperties milvusProperties
    ) {
        this.environment = environment;
        this.jwtProperties = jwtProperties;
        this.aiProperties = aiProperties;
        this.qwenProperties = qwenProperties;
        this.milvusProperties = milvusProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        validate();
    }

    void validate() {
        if (!isProduction()) {
            return;
        }

        List<String> failures = new ArrayList<>();
        validateJwtSecret(failures);
        validateDatabasePassword(failures);
        validateDemoData(failures);
        validateDevAuth(failures);
        validateApiDocs(failures);
        validateCors(failures);
        validateQwenApiKey(failures);
        validateMilvus(failures);

        if (!failures.isEmpty()) {
            String message = "Production startup safety check failed: " + String.join("; ", failures);
            log.error(message);
            throw new IllegalStateException(message);
        }
    }

    private boolean isProduction() {
        boolean prodProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile));
        String aifixEnv = firstNonBlank(environment.getProperty("AIFIX_ENV"), environment.getProperty("aifix.env"));
        return prodProfile || "prod".equalsIgnoreCase(aifixEnv);
    }

    private void validateJwtSecret(List<String> failures) {
        String secret = jwtProperties == null ? null : jwtProperties.secret();
        if (isBlank(secret)) {
            failures.add("AIFIX_JWT_SECRET must be configured");
            return;
        }
        if (DEFAULT_JWT_SECRETS.contains(normalize(secret))) {
            failures.add("AIFIX_JWT_SECRET must not use a default development value");
        }
    }

    private void validateDatabasePassword(List<String> failures) {
        String password = environment.getProperty("spring.datasource.password");
        if (isBlank(password)) {
            failures.add("MYSQL_PASSWORD/spring.datasource.password must be configured");
            return;
        }
        if (DEFAULT_DATABASE_PASSWORDS.contains(normalize(password))) {
            failures.add("MYSQL_PASSWORD/spring.datasource.password must not use a default development value");
        }
    }

    private void validateDemoData(List<String> failures) {
        boolean demoDataEnabled = environment.getProperty("aifix.demo-data.enabled", Boolean.class, true);
        if (demoDataEnabled) {
            failures.add("AIFIX_DEMO_DATA_ENABLED must be false");
        }
    }

    private void validateDevAuth(List<String> failures) {
        boolean devAuthEnabled = environment.getProperty("aifix.dev-auth.enabled", Boolean.class, false);
        if (devAuthEnabled) {
            failures.add("AIFIX_DEV_AUTH_ENABLED must be false");
        }
    }

    private void validateApiDocs(List<String> failures) {
        boolean apiDocsEnabled = environment.getProperty("springdoc.api-docs.enabled", Boolean.class, false);
        if (apiDocsEnabled) {
            failures.add("AIFIX_API_DOCS_ENABLED must be false");
        }
    }

    private void validateCors(List<String> failures) {
        String allowedOrigins = firstNonBlank(
                environment.getProperty("aifix.cors.allowed-origins"),
                environment.getProperty("AIFIX_CORS_ALLOWED_ORIGINS")
        );
        if (allowedOrigins != null && Arrays.stream(allowedOrigins.split(","))
                .map(String::strip)
                .anyMatch("*"::equals)) {
            failures.add("AIFIX_CORS_ALLOWED_ORIGINS must not contain wildcard origins");
        }
    }

    private void validateQwenApiKey(List<String> failures) {
        if (!isQwenRequired()) {
            return;
        }
        String apiKey = firstNonBlank(
                aiProperties == null || aiProperties.providers() == null || aiProperties.providers().qwen() == null
                        ? null
                        : aiProperties.providers().qwen().apiKey(),
                qwenProperties == null ? null : qwenProperties.apiKey()
        );
        if (isBlank(apiKey)) {
            failures.add("DASHSCOPE_API_KEY must be configured when qwen capabilities are enabled");
        }
    }

    private void validateMilvus(List<String> failures) {
        if (!isVectorRetrievalRequired()) {
            return;
        }
        if (milvusProperties == null || isBlank(milvusProperties.uri())) {
            failures.add("MILVUS_URI must be configured when vector retrieval is enabled");
        }
        if (milvusProperties == null || isBlank(milvusProperties.token())) {
            failures.add("MILVUS_TOKEN must be configured when vector retrieval is enabled");
        }
    }

    private boolean isQwenRequired() {
        return isProvider(aiProperties == null ? null : aiProperties.chat(), "qwen")
                || isProvider(aiProperties == null ? null : aiProperties.embedding(), "qwen")
                || isProvider(aiProperties == null ? null : aiProperties.vision(), "qwen")
                || isProvider(aiProperties == null ? null : aiProperties.ocr(), "qwen")
                || isFallbackProvider(aiProperties == null ? null : aiProperties.ocr(), "qwen")
                || isProvider(aiProperties == null ? null : aiProperties.imageDescription(), "qwen")
                || isProvider(aiProperties == null ? null : aiProperties.imageEdit(), "qwen")
                || isProvider(aiProperties == null ? null : aiProperties.rerank(), "qwen");
    }

    private boolean isVectorRetrievalRequired() {
        return !isProvider(aiProperties == null ? null : aiProperties.embedding(), "none");
    }

    private boolean isProvider(AiProperties.Capability capability, String expected) {
        String provider = firstNonBlank(
                capability == null ? null : capability.provider(),
                aiProperties == null ? null : aiProperties.defaultProvider(),
                "qwen"
        );
        return expected.equalsIgnoreCase(provider);
    }

    private boolean isFallbackProvider(AiProperties.Capability capability, String expected) {
        String provider = capability == null ? null : capability.fallbackProvider();
        return !isBlank(provider) && expected.equalsIgnoreCase(provider);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }
}
