package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.ApplicationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApplicationHistoryRepo extends JpaRepository<ApplicationHistory, Long> {
    List<ApplicationHistory> findByApplicationIdOrderByIdAsc(Long applicationId);
}
