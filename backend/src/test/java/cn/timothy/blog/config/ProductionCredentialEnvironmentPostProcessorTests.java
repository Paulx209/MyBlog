package cn.timothy.blog.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ProductionCredentialEnvironmentPostProcessorTests {

    @Test
    void rejectsMissingAndKnownWeakCredentialsWithoutLeakingValues() {
        MockEnvironment missing = environment("", "", "", "");
        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(missing))
            .hasMessageContaining("SPRING_DATASOURCE_USERNAME")
            .hasMessageNotContaining("admin123");

        MockEnvironment weakAdmin = environment(
            "blog_prod", "db-secret-that-is-long", "admin", "admin123"
        );
        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(weakAdmin))
            .hasMessageContaining("BLOG_ADMIN_PASSWORD")
            .hasMessageNotContaining("admin123");
    }

    @Test
    void rejectsShortOrUsernameMatchingPasswords() {
        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("blog_prod", "short", "admin", "safe-admin-password")
        )).hasMessageContaining("SPRING_DATASOURCE_PASSWORD");

        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("same-value-that-is-long", "same-value-that-is-long", "admin", "safe-admin-password")
        )).hasMessageContaining("SPRING_DATASOURCE_PASSWORD");
    }

    @Test
    void acceptsStrongProductionCredentials() {
        assertThatCode(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("blog_prod", "db-8Z!pQ2xL9vK4mN7s", "site_admin", "admin-9T!rW3yU6iO1pA5d")
        )).doesNotThrowAnyException();
    }

    private MockEnvironment environment(String dbUser, String dbPassword, String adminUser, String adminPassword) {
        return new MockEnvironment()
            .withProperty("spring.datasource.username", dbUser)
            .withProperty("spring.datasource.password", dbPassword)
            .withProperty("blog.admin.username", adminUser)
            .withProperty("blog.admin.password", adminPassword);
    }
}
