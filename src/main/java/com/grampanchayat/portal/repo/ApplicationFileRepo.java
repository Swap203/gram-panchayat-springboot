package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.ApplicationFile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApplicationFileRepo extends JpaRepository<ApplicationFile, Long> {
    List<ApplicationFile> findByApplicationId(Long applicationId);
}
