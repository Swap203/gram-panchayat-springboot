package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "certificates")
public class Certificate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 60) public String certNo;
    @Column(nullable = false) public Long applicationId;
    @Column(nullable = false, unique = true, length = 20) public String verifyCode;
    @Column(length = 100000) public String bodyMr;
    @Column(length = 100000) public String bodyEn;
    public Long issuedBy;
    @Column(length = 200) public String signatory;
    @Column(nullable = false) public LocalDateTime issuedAt = LocalDateTime.now();
    public boolean revoked = false;
    /** mr | en | both – languages the certificate was issued in. Null on old rows = both. */
    @Column(length = 5) public String languages = "both";

    public java.util.List<String> langs() {
        return "mr".equals(languages) ? java.util.List.of("mr") : "en".equals(languages) ? java.util.List.of("en") : java.util.List.of("mr", "en");
    }
}
