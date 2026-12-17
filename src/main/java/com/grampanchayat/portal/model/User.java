package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 60) public String username;
    @Column(nullable = false) public String passwordHash;
    @Column(nullable = false, length = 150) public String fullName;
    @Column(length = 150) public String designation;
    /** admin | officer | operator */
    @Column(nullable = false, length = 20) public String role = "operator";
    public boolean active = true;
    public boolean mustChangePassword = false;
    public LocalDateTime lastLoginAt;
    public LocalDateTime createdAt = LocalDateTime.now();
}
