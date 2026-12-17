package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepo extends JpaRepository<Notification, Long> {
    List<Notification> findByApplicationIdOrderByIdDesc(Long applicationId);
}
