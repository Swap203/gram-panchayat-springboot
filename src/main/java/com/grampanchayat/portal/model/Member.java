package com.grampanchayat.portal.model;

import jakarta.persistence.*;

@Entity
@Table(name = "members")
public class Member {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    /** elected | staff | committee */
    @Column(nullable = false, length = 20) public String memberType = "elected";
    @Column(nullable = false, length = 150) public String nameEn;
    @Column(length = 150) public String nameMr;
    @Column(length = 150) public String designationEn;
    @Column(length = 150) public String designationMr;
    @Column(length = 30) public String ward;
    @Column(length = 20) public String phone;
    @Column(length = 150) public String email;
    public String photo;
    @Column(length = 100000) public String responsibilitiesEn;
    @Column(length = 100000) public String responsibilitiesMr;
    public Integer sortOrder = 0;
    public boolean active = true;
}
