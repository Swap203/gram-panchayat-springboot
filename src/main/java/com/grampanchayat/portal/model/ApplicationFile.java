package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "application_files", indexes = @Index(name = "idx_af_app", columnList = "applicationId"))
public class ApplicationFile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public Long applicationId;
    @Column(length = 150) public String label;
    @Column(nullable = false) public String storedName;
    @Column(nullable = false) public String originalName;
    @Column(nullable = false, length = 100) public String mime;
    public long size;
    public LocalDateTime createdAt = LocalDateTime.now();
}
