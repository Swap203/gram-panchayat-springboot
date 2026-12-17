package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ApplicationRepo extends JpaRepository<Application, Long>, JpaSpecificationExecutor<Application> {
    Optional<Application> findByAppNoAndMobile(String appNo, String mobile);
    Optional<Application> findByAppNo(String appNo);
    long countByStatusIn(Collection<String> statuses);
    long countByCreatedAtAfter(LocalDateTime t);
    long countByDocumentTypeId(Long documentTypeId);
    List<Application> findTop8ByOrderByIdDesc();
    List<Application> findByCreatedAtAfter(LocalDateTime t);

    @Query("select count(distinct a.mobile) from Application a")
    long countCitizens();

    @Query("select a.documentTypeId, count(a) from Application a group by a.documentTypeId")
    List<Object[]> countByType();
}
