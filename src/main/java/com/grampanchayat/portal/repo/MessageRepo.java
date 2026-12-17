package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepo extends JpaRepository<Message, Long> {
    Page<Message> findByKindOrderByIdDesc(String kind, Pageable p);
    Page<Message> findAllByOrderByIdDesc(Pageable p);
    long countByStatus(String status);
}
