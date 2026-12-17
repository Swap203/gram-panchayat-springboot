package com.grampanchayat.portal.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

/** Simple arithmetic question against spam bots. */
@Service
public class CaptchaService {
    private final SecureRandom rnd = new SecureRandom();

    public String question(HttpSession s, String key) {
        int a = rnd.nextInt(9) + 1, b = rnd.nextInt(9) + 1;
        s.setAttribute("cap_" + key, a + b);
        return a + " + " + b + " = ?";
    }

    public boolean check(HttpSession s, String key, String answer) {
        Object v = s.getAttribute("cap_" + key);
        s.removeAttribute("cap_" + key);
        try { return v != null && Integer.parseInt(answer == null ? "" : answer.trim()) == (Integer) v; }
        catch (NumberFormatException e) { return false; }
    }
}
