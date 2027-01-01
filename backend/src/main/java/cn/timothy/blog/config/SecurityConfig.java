package cn.timothy.blog.config;

import cn.timothy.blog.api.ClientRequestInfo;
import cn.timothy.blog.logging.RequestLoggingFilter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.server.CookieSameSiteSupplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {

    /**
     * 匿名公开写接口不携带任何环境凭据，跨站伪造无法获得额外权限，按 IP 限流即可；
     * 登录接口是 SPA 冷启动时可能发出的首个请求，若因缺少 token 被拒会直接锁死入口。
     */
    private static final String CSRF_COOKIE_NAME = "XSRF-TOKEN";

    private static final String[] CSRF_EXEMPT_PATTERNS = {
        "/api/analytics/page",
        "/api/auth/login",
        "/api/posts/*/comments",
        "/api/presence",
        "/api/presence/viewers",
        "/api/presence/wave",
        "/api/presence/waves",
        "/api/chat/**"
    };

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        BlogLoggingProperties loggingProperties,
        ClientRequestInfo clientRequestInfo,
        CsrfTokenRepository csrfTokenRepository
    ) throws Exception {
        RequestLoggingFilter requestLoggingFilter = new RequestLoggingFilter(loggingProperties, clientRequestInfo);
        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfTokenRepository)
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                .ignoringRequestMatchers(CSRF_EXEMPT_PATTERNS)
            )
            .cors(Customizer.withDefaults())
            .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
            .addFilterAfter(requestLoggingFilter, AnonymousAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/health").permitAll()
                .requestMatchers(HttpMethod.GET, "/rss.xml", "/sitemap.xml", "/robots.txt").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/analytics/page").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/posts", "/api/posts/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/notes").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/series", "/api/series/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/archive").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/categories", "/api/categories/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/search").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/site-profile").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/presence", "/api/presence/day").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/presence", "/api/presence/viewers",
                    "/api/presence/wave", "/api/presence/waves").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/posts/*/comments").permitAll()
                .requestMatchers("/api/chat/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/auth/**").authenticated()
                .anyRequest().authenticated()
            );

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * Secure 默认只跟随 request.isSecure()，反向代理终止 TLS 时会退化成明文 Cookie，
     * 必须与会话 Cookie 共用同一开关。SameSite 无法在此设置：saveToken 最终降级为
     * jakarta Cookie，该属性会被丢弃，改由 {@link #csrfCookieSameSiteSupplier()} 在容器层补齐。
     */
    @Bean
    CsrfTokenRepository csrfTokenRepository(
        @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie
    ) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setSecure(secureCookie);
        return repository;
    }

    @Bean
    CookieSameSiteSupplier csrfCookieSameSiteSupplier() {
        return CookieSameSiteSupplier.ofLax().whenHasName(CSRF_COOKIE_NAME);
    }

    /**
     * 登录在 AuthController 内手写完成，不经过 UsernamePasswordAuthenticationFilter，
     * 因此过滤器链默认的会话固定防护不会生效，必须显式在认证边界轮换 session id 与 CSRF token。
     */
    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
        return new CompositeSessionAuthenticationStrategy(List.of(
            new ChangeSessionIdAuthenticationStrategy(),
            new CsrfAuthenticationStrategy(csrfTokenRepository)
        ));
    }
}
