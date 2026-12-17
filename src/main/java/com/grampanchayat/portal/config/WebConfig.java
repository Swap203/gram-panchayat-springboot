package com.grampanchayat.portal.config;

import com.grampanchayat.portal.model.User;
import com.grampanchayat.portal.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import java.nio.file.Paths;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AppProperties props;
    private final AuthService auth;

    public WebConfig(AppProperties props, AuthService auth) { this.props = props; this.auth = auth; }

    /** Marathi by default; ?lang=en / ?lang=mr switches and is remembered in a cookie for a year. */
    @Bean
    public LocaleResolver localeResolver() {
        CookieLocaleResolver r = new CookieLocaleResolver("lang");
        r.setDefaultLocale(Locale.forLanguageTag("mr"));
        r.setCookieMaxAge(Duration.ofDays(365));
        return r;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        LocaleChangeInterceptor lci = new LocaleChangeInterceptor();
        lci.setParamName("lang");
        lci.setIgnoreInvalidLocale(true);
        registry.addInterceptor(lci);

        // Force a password change for new / reset accounts before using the admin panel.
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
                User u = auth.current();
                if (u != null && u.mustChangePassword) {
                    res.sendRedirect(req.getContextPath() + "/admin/password?force=1");
                    return false;
                }
                return true;
            }
        }).addPathPatterns("/admin/**").excludePathPatterns("/admin/password", "/admin/logout", "/admin/login");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String dir = Paths.get(props.uploadDir()).toAbsolutePath().normalize().toUri().toString();
        if (!dir.endsWith("/")) dir = dir + "/";
        registry.addResourceHandler("/uploads/**").addResourceLocations(dir)
                .setCacheControl(CacheControl.maxAge(7, TimeUnit.DAYS));
    }
}
