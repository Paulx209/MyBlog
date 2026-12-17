package cn.timothy.blog.config;

import cn.timothy.blog.service.BoundedFixedWindowRateLimiter;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RateLimitConfig {

    @Bean
    Clock applicationClock() {
        return Clock.systemUTC();
    }

    @Bean
    BoundedFixedWindowRateLimiter boundedFixedWindowRateLimiter(Clock applicationClock) {
        return new BoundedFixedWindowRateLimiter(applicationClock, 10_000);
    }
}
