package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "application_history", indexes = @Index(name = "idx_ah_app", columnList = "applicationId"))
public class ApplicationHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public Long applicationId;
    @Column(nullable = false, length = 30) public String status;
    @Column(length = 2000) public String remarks;
    public Long userId;
    @Column(length = 150) public String byName;
    public LocalDateTime createdAt = LocalDateTime.now();

    public ApplicationHistory() {}
    public ApplicationHistory(Long applicationId, String status, String remarks, User by) {
        this.applicationId = applicationId; this.status = status; this.remarks = remarks;
        if (by != null) { this.userId = by.id; this.byName = by.fullName; }
    }
}
