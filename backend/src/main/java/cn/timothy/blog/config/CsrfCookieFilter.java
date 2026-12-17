package cn.timothy.blog.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Spring Security 6 延迟加载 CSRF token，未被读取时不会下发 Cookie。
 * SPA 需要在首个请求后就能拿到 XSRF-TOKEN，因此这里强制物化。
 */
class CsrfCookieFilter extends OncePerRequestFilter {

    private static final String[] SKIPPED_PREFIXES = {"/api/health", "/uploads/", "/rss.xml", "/sitemap.xml", "/robots.txt"};

    /** 爬虫与健康检查不会发起写操作，给它们下发 Set-Cookie 只会让这些响应无法被缓存。 */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        for (String prefix : SKIPPED_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken();
        }
        chain.doFilter(request, response);
    }
}
