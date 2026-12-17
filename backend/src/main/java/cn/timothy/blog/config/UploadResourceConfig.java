package cn.timothy.blog.config;

import java.nio.file.Path;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties(BlogUploadProperties.class)
public class UploadResourceConfig implements WebMvcConfigurer {

    private final BlogUploadProperties properties;

    public UploadResourceConfig(BlogUploadProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String pattern = normalizePublicPath(properties.getPublicPath()) + "/**";
        String location = Path.of(properties.getRootDir())
            .toAbsolutePath()
            .normalize()
            .toUri()
            .toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler(pattern).addResourceLocations(location);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(
                HttpServletRequest request,
                HttpServletResponse response,
                Object handler
            ) {
                response.setHeader("X-Content-Type-Options", "nosniff");
                return true;
            }
        }).addPathPatterns(normalizePublicPath(properties.getPublicPath()) + "/**");
    }

    private String normalizePublicPath(String publicPath) {
        if (publicPath == null || publicPath.isBlank()) {
            return "/uploads";
        }
        String trimmed = publicPath.trim();
        String prefixed = trimmed.startsWith("/") ? trimmed : "/" + trimmed;
        return prefixed.endsWith("/") ? prefixed.substring(0, prefixed.length() - 1) : prefixed;
    }
}
