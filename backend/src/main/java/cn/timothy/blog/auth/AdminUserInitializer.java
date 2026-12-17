package cn.timothy.blog.auth;

import cn.timothy.blog.domain.User;
import cn.timothy.blog.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminUserInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String displayName;

    public AdminUserInitializer(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        @Value("${blog.admin.username:admin}") String username,
        @Value("${blog.admin.password:admin123}") String password,
        @Value("${blog.admin.display-name:Sonicge}") String displayName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
        this.displayName = displayName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        java.util.List<User> users = userRepository.findAll();
        if (users.size() > 1) {
            throw new IllegalStateException("Multiple administrator records found; resolve them before startup");
        }
        User existing = users.isEmpty() ? null : users.get(0);
        if (existing != null) {
            boolean changed = false;
            if (!username.equals(existing.getUsername())) {
                existing.setUsername(username);
                changed = true;
            }
            if (!displayName.equals(existing.getDisplayName())) {
                existing.setDisplayName(displayName);
                changed = true;
            }
            // 没有站内改密入口，配置就是唯一的凭据来源，否则轮换密码将永久失效
            if (!passwordEncoder.matches(password, existing.getPasswordHash())) {
                existing.setPasswordHash(passwordEncoder.encode(password));
                changed = true;
            }
            if (changed) {
                userRepository.save(existing);
            }
            return;
        }

        User admin = new User();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setDisplayName(displayName);
        userRepository.save(admin);
    }
}
