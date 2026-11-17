package com.hpb.cbs.config;

import com.hpb.cbs.service.StaffDirectory;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Staff with a temporary password must choose a new one before using any page (CBS-2519).
 */
@Configuration
public class StaffPasswordConfig implements WebMvcConfigurer {

    @Autowired
    private StaffDirectory staffDirectory;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                    throws Exception {
                if (SecurityUtils.isStaff() && staffDirectory.mustChangePassword(SecurityUtils.currentUsername())) {
                    response.sendRedirect(request.getContextPath() + "/staff/password");
                    return false;
                }
                return true;
            }
        }).addPathPatterns("/dashboard", "/teller/**", "/admin/**", "/accounts/**", "/bulk-payments/**", "/loans/**");
    }
}
