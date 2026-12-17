package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "birthdays")
public class Birthday {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 150) public String nameEn;
    @Column(length = 150) public String nameMr;
    @Column(nullable = false) public LocalDate dob;
    public String photo;
    @Column(length = 60) public String ward;
    @Column(length = 20) public String phone;
    @Column(length = 500) public String messageEn;
    @Column(length = 500) public String messageMr;
    public boolean consent = false;
    public boolean active = true;

    // computed for display, not stored
    @Transient public int inDays;
    @Transient public LocalDate nextDate;
}
