package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.DocumentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface DocumentTypeRepo extends JpaRepository<DocumentType, Long> {
    List<DocumentType> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<DocumentType> findAllByOrderBySortOrderAscIdAsc();
    Optional<DocumentType> findByCodeAndActiveTrue(String code);
    Optional<DocumentType> findByCode(String code);

    @Query("select d from DocumentType d where d.active = true and (lower(d.nameEn) like lower(concat('%', :q, '%')) or d.nameMr like concat('%', :q, '%') or lower(d.descEn) like lower(concat('%', :q, '%')) or d.descMr like concat('%', :q, '%'))")
    List<DocumentType> search(@Param("q") String q);

    @Query("select d from DocumentType d where (:q = '' or lower(d.nameEn) like lower(concat('%', :q, '%')) or d.nameMr like concat('%', :q, '%')) order by d.sortOrder, d.id")
    Page<DocumentType> adminSearch(@Param("q") String q, Pageable p);
}
