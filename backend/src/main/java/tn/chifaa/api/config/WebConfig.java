package tn.chifaa.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tn.chifaa.api.security.ActiveStaffInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ActiveStaffInterceptor activeStaff;

    public WebConfig(ActiveStaffInterceptor activeStaff) {
        this.activeStaff = activeStaff;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(activeStaff)
                .addPathPatterns("/api/v1/staff/**")
                .excludePathPatterns("/api/v1/staff/auth/**");
    }
}
