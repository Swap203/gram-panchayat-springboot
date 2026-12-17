package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Birthday;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface BirthdayRepo extends JpaRepository<Birthday, Long> {
    List<Birthday> findByActiveTrueAndConsentTrue();

    @Query("select b from Birthday b where (:q = '' or lower(b.nameEn) like lower(concat('%', :q, '%')) or b.nameMr like concat('%', :q, '%')) order by b.id desc")
    Page<Birthday> search(@Param("q") String q, Pageable p);
}
