package ru.mipt.carebridge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import ru.mipt.carebridge.service.RateLimitService;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RateLimitService rateLimitService;

    public WebConfig(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(rateLimitService))
                .excludePathPatterns(
                        "/api/v1/circles/*/sos",
                        "/api/v1/circles/*/sos/**"
                );
    }
}
