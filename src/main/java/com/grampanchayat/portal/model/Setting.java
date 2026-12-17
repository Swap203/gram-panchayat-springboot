package com.grampanchayat.portal.model;

import jakarta.persistence.*;

@Entity
@Table(name = "settings")
public class Setting {
    @Id @Column(name = "k", length = 100) public String k;
    @Column(name = "v", length = 100000) public String v;
    public Setting() {}
    public Setting(String k, String v) { this.k = k; this.v = v; }
}
