package com.grampanchayat.portal.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page needs. */
@ControllerAdvice
public class GlobalAdvice {
    @ModelAttribute
    public void common(Model model, HttpServletRequest req) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        model.addAttribute("currentPath", uri.startsWith(ctx) ? uri.substring(ctx.length()) : uri);
        String q = req.getQueryString();
        model.addAttribute("queryString", q == null ? "" : q.replaceAll("(^|&)lang=[^&]*", ""));
    }
}
