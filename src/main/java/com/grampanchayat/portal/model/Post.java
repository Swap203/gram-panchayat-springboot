package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** One table for every kind of website content: notice, news, event, gallery, scheme, development, document, ad, slide, place, facility. */
@Entity
@Table(name = "posts", indexes = @Index(name = "idx_posts_type", columnList = "type,active"))
public class Post {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 20) public String type;
    @Column(nullable = false) public String titleEn = "";
    public String titleMr;
    @Column(length = 100000) public String bodyEn;
    @Column(length = 100000) public String bodyMr;
    public String image;
    public String file;
    @Column(length = 500) public String videoUrl;
    @Column(length = 500) public String linkUrl;
    public LocalDate eventDate;
    @Column(length = 20) public String eventTime;
    public LocalDate endDate;
    public String location;
    @Column(length = 60) public String category;
    @Column(length = 150) public String contactName;
    @Column(length = 30) public String contactPhone;
    @Column(length = 20) public String position;
    public boolean isImportant = false;
    public boolean active = true;
    public Integer sortOrder = 0;
    @Column(nullable = false) public LocalDateTime createdAt = LocalDateTime.now();
}
