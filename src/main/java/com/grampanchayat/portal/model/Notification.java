package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long applicationId;
    @Column(nullable = false, length = 20) public String channel;
    @Column(nullable = false, length = 150) public String recipient;
    @Column(nullable = false, length = 2000) public String message;
    @Column(nullable = false, length = 20) public String status;
    public LocalDateTime createdAt = LocalDateTime.now();
}
