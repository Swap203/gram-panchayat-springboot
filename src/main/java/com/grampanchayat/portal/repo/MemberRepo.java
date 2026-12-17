package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MemberRepo extends JpaRepository<Member, Long> {
    List<Member> findByMemberTypeAndActiveTrueOrderBySortOrderAscIdAsc(String memberType);

    @Query("select m from Member m where (:q = '' or lower(m.nameEn) like lower(concat('%', :q, '%')) or m.nameMr like concat('%', :q, '%')) order by m.sortOrder, m.id")
    Page<Member> search(@Param("q") String q, Pageable p);
}
