package com.grampanchayat.portal.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "document_types")
public class DocumentType {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 30) public String code;
    @Column(nullable = false, length = 150) public String nameEn;
    @Column(length = 150) public String nameMr;
    @Column(length = 100000) public String descEn;
    @Column(length = 100000) public String descMr;
    @Column(length = 100000) public String eligibilityEn;
    @Column(length = 100000) public String eligibilityMr;
    @Column(length = 100000) public String requiredDocsEn;
    @Column(length = 100000) public String requiredDocsMr;
    @Column(length = 100000) public String rulesEn;
    @Column(length = 100000) public String rulesMr;
    @Column(precision = 10, scale = 2) public BigDecimal fee = BigDecimal.ZERO;
    public Integer processingDays = 7;
    @Column(length = 150) public String authorityEn;
    @Column(length = 150) public String authorityMr;
    public boolean aadhaarRequired = false;
    /** JSON list: [{"key":"child_name","en":"Child name","mr":"बाळाचे नाव","type":"text|date|textarea","required":true}] */
    @Column(length = 100000) public String extraFields;
    @Column(length = 100000) public String templateMr;
    @Column(length = 100000) public String templateEn;
    public String formFile;
    public boolean active = true;
    public Integer sortOrder = 0;
}
