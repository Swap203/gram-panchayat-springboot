package com.grampanchayat.portal.service;

import com.grampanchayat.portal.model.User;
import com.grampanchayat.portal.repo.UserRepo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

/** Loads staff users for Spring Security and gives access to the logged-in user. Template bean: ${@auth}. */
@Service("auth")
public class AuthService implements UserDetailsService {
    private final UserRepo users;
    private final LoginAttemptService attempts;

    public AuthService(UserRepo users, LoginAttemptService attempts) { this.users = users; this.attempts = attempts; }

    @Override
    public UserDetails loadUserByUsername(String username) {
        if (attempts.blocked(clientIp())) throw new LockedException("Too many attempts");
        User u = users.findByUsername(username == null ? "" : username.trim().toLowerCase())
                .filter(x -> x.active).orElseThrow(() -> new UsernameNotFoundException("not found"));
        return new org.springframework.security.core.userdetails.User(u.username, u.passwordHash,
                List.of(new SimpleGrantedAuthority("ROLE_" + u.role.toUpperCase())));
    }

    public User current() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || "anonymousUser".equals(a.getPrincipal())) return null;
        return users.findByUsername(a.getName()).orElse(null);
    }

    public boolean has(String... roles) {
        User u = current();
        if (u == null) return false;
        for (String r : roles) if (r.equals(u.role)) return true;
        return false;
    }
    public boolean hasAny(java.util.List<String> roles) { return has(roles.toArray(new String[0])); }
    public boolean isOfficer() { return has("admin", "officer"); }
    public boolean isAdmin() { return has("admin"); }

    public static String clientIp() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest r = sra.getRequest();
            return r.getRemoteAddr();
        }
        return "?";
    }
}
