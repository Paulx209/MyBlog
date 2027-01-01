package cn.timothy.blog.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    void acceptsEightCharacterAdminAndSixteenCharacterDatabasePasswords() {
        assertThatCode(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("blog_prod", "abcd1234EFGH5678", "site_admin", "Ab3!cd4?")
        )).doesNotThrowAnyException();
    }

    @Test
    void rejectsPasswordsOneCharacterBelowTheirRespectiveMinimums() {
        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("blog_prod", "abcd1234EFGH5678", "site_admin", "Ab3!cd4")
        )).hasMessageContaining("BLOG_ADMIN_PASSWORD").hasMessageNotContaining("Ab3!cd4");

        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("blog_prod", "abcd1234EFGH567", "site_admin", "Ab3!cd4?")
        )).hasMessageContaining("SPRING_DATASOURCE_PASSWORD");
    }

    @Test
    void rejectsUsernameMatchingPasswords() {
        assertThatThrownBy(() -> ProductionCredentialEnvironmentPostProcessor.validate(
            environment("blog_prod", "db-secret-that-is-long", "site_admin", "SITE_ADMIN")
        )).hasMessageContaining("BLOG_ADMIN_PASSWORD");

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
