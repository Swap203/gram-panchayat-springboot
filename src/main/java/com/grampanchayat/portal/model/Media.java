package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "media", indexes = @Index(name = "idx_media_post", columnList = "postId"))
public class Media {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public Long postId;
    /** image | video | youtube */
    @Column(nullable = false, length = 10) public String kind = "image";
    @Column(nullable = false, length = 500) public String path;
    public String caption;
    public LocalDateTime createdAt = LocalDateTime.now();
}
