package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Contact enquiry, complaint or suggestion from the public. */
@Entity
@Table(name = "messages")
public class Message {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 20) public String kind = "contact";
    @Column(nullable = false, length = 150) public String name;
    @Column(length = 15) public String mobile;
    @Column(length = 30) public String ward;
    public String subject;
    @Column(nullable = false, length = 5000) public String message;
    @Column(nullable = false, length = 20) public String status = "NEW";
    @Column(length = 2000) public String reply;
    public LocalDateTime createdAt = LocalDateTime.now();
}
