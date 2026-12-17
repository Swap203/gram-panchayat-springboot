package com.grampanchayat.portal.config;

import com.grampanchayat.portal.repo.UserRepo;
import com.grampanchayat.portal.service.AuthService;
import com.grampanchayat.portal.service.LoginAttemptService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import java.time.LocalDateTime;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, LoginAttemptService attempts, UserRepo users, AuthService auth) throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/admin/login", "/css/**", "/js/**").permitAll()
                .requestMatchers("/admin/theme/**", "/admin/settings/**", "/admin/users/**", "/admin/backup/**",
                        "/admin/manage/members/**", "/admin/manage/doctypes/**").hasRole("ADMIN")
                .requestMatchers("/admin/manual-certificate/**", "/admin/manual-certificate").hasAnyRole("ADMIN", "OFFICER")
                .requestMatchers("/admin/**").hasAnyRole("ADMIN", "OFFICER", "OPERATOR")
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/actuator/**").denyAll()
                .anyRequest().permitAll())
            .formLogin(f -> f
                .loginPage("/admin/login")
                .loginProcessingUrl("/admin/login")
                .successHandler((req, res, authn) -> {
                    attempts.succeeded(req.getRemoteAddr());
                    users.findByUsername(authn.getName()).ifPresent(u -> { u.lastLoginAt = LocalDateTime.now(); users.save(u); });
                    res.sendRedirect(req.getContextPath() + "/admin");
                })
                .failureHandler((req, res, ex) -> {
                    if (!(ex instanceof LockedException)) attempts.failed(req.getRemoteAddr());
                    res.sendRedirect(req.getContextPath() + "/admin/login?error=" + (ex instanceof LockedException ? "locked" : "1"));
                })
                .permitAll())
            .logout(l -> l.logoutUrl("/admin/logout").logoutSuccessUrl("/admin/login?logout"))
            .userDetailsService(auth)
            .headers(h -> h
                .frameOptions(fo -> fo.sameOrigin())
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
            .sessionManagement(s -> s.sessionFixation(sf -> sf.migrateSession()));
        return http.build();
    }
}
