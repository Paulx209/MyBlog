package cn.timothy.blog.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.timothy.blog.domain.User;
import cn.timothy.blog.repository.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminUserInitializerTests {

    @Test
    void configuredCredentialsRenameAndRotateTheSoleExistingAdministrator() {
        UserRepository repository = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        User legacy = new User();
        legacy.setUsername("admin");
        legacy.setPasswordHash("legacy-hash");
        legacy.setDisplayName("Legacy");
        when(repository.findAll()).thenReturn(List.of(legacy));
        when(encoder.matches("a-production-password", "legacy-hash")).thenReturn(false);
        when(encoder.encode("a-production-password")).thenReturn("rotated-hash");
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        new AdminUserInitializer(
            repository,
            encoder,
            "production-admin",
            "a-production-password",
            "Production Admin"
        ).run(null);

        assertThat(legacy.getUsername()).isEqualTo("production-admin");
        assertThat(legacy.getPasswordHash()).isEqualTo("rotated-hash");
        assertThat(legacy.getDisplayName()).isEqualTo("Production Admin");
        verify(repository).save(legacy);
    }
}
