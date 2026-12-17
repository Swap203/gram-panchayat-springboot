package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Certificate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CertificateRepo extends JpaRepository<Certificate, Long> {
    List<Certificate> findByApplicationIdOrderByIdDesc(Long applicationId);
    Optional<Certificate> findFirstByApplicationIdAndRevokedFalseOrderByIdDesc(Long applicationId);
    boolean existsByCertNo(String certNo);
    boolean existsByVerifyCode(String code);
    long countByRevokedFalse();

    @Query("select c from Certificate c, Application a where a.id = c.applicationId and a.source = 'manual' order by c.id desc")
    List<Certificate> recentManual(Pageable p);

    @Query("select c from Certificate c where c.verifyCode = :code or c.certNo = :code")
    Optional<Certificate> findByCode(@Param("code") String code);

    @Query("select count(c) from Certificate c, Application a where a.id = c.applicationId and a.documentTypeId = :typeId and c.issuedAt >= :from")
    long countForTypeSince(@Param("typeId") Long typeId, @Param("from") LocalDateTime from);

    @Query("select c from Certificate c, Application a where a.id = c.applicationId and (:q = '' or c.certNo like concat('%', :q, '%') or c.verifyCode like concat('%', :q, '%') or a.appNo like concat('%', :q, '%') or a.fullName like concat('%', :q, '%')) order by c.id desc")
    Page<Certificate> search(@Param("q") String q, Pageable p);
}
