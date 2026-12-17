package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "applications", indexes = {
        @Index(name = "idx_app_status", columnList = "status"),
        @Index(name = "idx_app_mobile", columnList = "mobile")})
public class Application {
    public static final java.util.List<String> STATUSES = java.util.List.of(
            "SUBMITTED", "UNDER_VERIFICATION", "PENDING_DOCUMENTS", "APPROVED", "REJECTED", "DOCUMENT_GENERATED", "READY_FOR_COLLECTION");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, length = 30) public String appNo;
    @Column(nullable = false) public Long documentTypeId;
    @Column(nullable = false, length = 150) public String fullName;
    @Column(length = 150) public String relativeName;
    @Column(nullable = false, length = 15) public String mobile;
    @Column(length = 150) public String email;
    @Column(length = 20) public String aadhaarMasked;
    @Column(nullable = false, length = 1000) public String address;
    @Column(length = 30) public String ward;
    @Column(length = 100) public String village;
    @Column(length = 500) public String purpose;
    @Column(length = 100000) public String extraData;
    @Column(nullable = false, length = 30) public String status = "SUBMITTED";
    @Column(length = 2000) public String remarks;
    @Column(nullable = false, length = 5) public String lang = "mr";
    /** online (citizen applied on the website) or manual (prepared by staff at the office). Null on old rows = online. */
    @Column(length = 10) public String source = "online";
    public Long approvedBy;
    public LocalDateTime approvedAt;
    @Column(nullable = false) public LocalDateTime createdAt = LocalDateTime.now();
    @Column(nullable = false) public LocalDateTime updatedAt = LocalDateTime.now();
}
