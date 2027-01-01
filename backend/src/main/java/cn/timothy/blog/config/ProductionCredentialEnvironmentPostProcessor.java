package cn.timothy.blog.config;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

/** Validates production credentials before the application context or web server starts. */
public class ProductionCredentialEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final int DATABASE_PASSWORD_MIN_LENGTH = 16;
    private static final int ADMIN_PASSWORD_MIN_LENGTH = 8;
    private static final Set<String> WEAK_VALUES = Set.of(
        "admin123", "blog_password", "root_password", "password", "changeme"
    );

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (Arrays.stream(environment.getActiveProfiles()).noneMatch("prod"::equalsIgnoreCase)) {
            return;
        }
        validate(environment);
    }

    static void validate(ConfigurableEnvironment environment) {
        validateUsername(environment, "SPRING_DATASOURCE_USERNAME", "spring.datasource.username");
        validateUsername(environment, "BLOG_ADMIN_USERNAME", "blog.admin.username");
        validatePassword(
            environment,
            "SPRING_DATASOURCE_PASSWORD",
            "spring.datasource.password",
            environment.getProperty("spring.datasource.username"),
            DATABASE_PASSWORD_MIN_LENGTH
        );
        validatePassword(
            environment,
            "BLOG_ADMIN_PASSWORD",
            "blog.admin.password",
            environment.getProperty("blog.admin.username"),
            ADMIN_PASSWORD_MIN_LENGTH
        );
    }

    private static void validateUsername(ConfigurableEnvironment environment, String variable, String property) {
        if (!StringUtils.hasText(environment.getProperty(property))) {
            reject(variable);
        }
    }

    private static void validatePassword(
        ConfigurableEnvironment environment,
        String variable,
        String property,
        String username,
        int minLength
    ) {
        String value = environment.getProperty(property);
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        String normalizedUsername = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (!StringUtils.hasText(value)
            || value.length() < minLength
            || WEAK_VALUES.contains(normalized)
            || (!normalizedUsername.isEmpty() && normalized.equals(normalizedUsername))) {
            reject(variable);
        }
    }

    private static void reject(String variable) {
        throw new IllegalStateException("Production credential is missing or unsafe: " + variable);
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
