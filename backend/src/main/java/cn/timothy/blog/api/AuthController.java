package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.LoginRequest;
import cn.timothy.blog.api.dto.UserResponse;
import cn.timothy.blog.auth.BlogUserDetails;
import cn.timothy.blog.logging.SecurityEventLogger;
import cn.timothy.blog.service.LoginAttemptLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityEventLogger securityEventLogger;
    private final LoginAttemptLimiter loginAttemptLimiter;

    public AuthController(
        AuthenticationManager authenticationManager,
        SecurityContextRepository securityContextRepository,
        SessionAuthenticationStrategy sessionAuthenticationStrategy,
        SecurityEventLogger securityEventLogger,
        LoginAttemptLimiter loginAttemptLimiter
    ) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.securityEventLogger = securityEventLogger;
        this.loginAttemptLimiter = loginAttemptLimiter;
    }

    @PostMapping("/login")
    UserResponse login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        loginAttemptLimiter.checkAllowed(httpRequest, request.username());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );
        } catch (AuthenticationException ex) {
            securityEventLogger.loginFailed(httpRequest, request.username(), ex.getClass().getSimpleName());
            loginAttemptLimiter.recordFailure(httpRequest, request.username());
            throw ex;
        }
        loginAttemptLimiter.recordSuccess(httpRequest, request.username());
        sessionAuthenticationStrategy.onAuthentication(authentication, httpRequest, httpResponse);
        materializeCsrfToken(httpRequest);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        securityEventLogger.loginSucceeded(httpRequest, authentication.getName());
        return toResponse((BlogUserDetails) authentication.getPrincipal());
    }

    @PostMapping("/logout")
    void logout(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication == null ? "anonymous" : authentication.getName();
        SecurityContextHolder.clearContext();
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
        securityEventLogger.logout(request, username);
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal BlogUserDetails userDetails) {
        return toResponse(userDetails);
    }

    /**
     * CsrfAuthenticationStrategy 轮换时只删除旧 Cookie，新 token 是惰性的；
     * 链首的 CsrfCookieFilter 早已执行完毕，必须在响应提交前就地物化，否则登录响应只带删除指令。
     */
    private void materializeCsrfToken(HttpServletRequest request) {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken();
        }
    }

    private UserResponse toResponse(BlogUserDetails userDetails) {
        return new UserResponse(userDetails.id(), userDetails.getUsername(), userDetails.displayName());
    }
}
