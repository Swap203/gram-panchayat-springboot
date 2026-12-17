package com.grampanchayat.portal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Values from application.properties (prefix "app"). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String uploadDir,       // public uploads, served at /uploads/**
        String privateDir,      // applicant documents, never served directly
        String baseUrl,         // e.g. https://gp-example.in (used in certificate QR); blank = auto
        int uploadMaxMb,
        boolean seedDemo,
        String adminUsername,
        String adminPassword,
        String villageMr,
        String villageEn,
        Sms sms) {

    public record Sms(boolean enabled, String url) {}
}
