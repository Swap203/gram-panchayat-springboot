package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Setting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingRepo extends JpaRepository<Setting, String> {}
