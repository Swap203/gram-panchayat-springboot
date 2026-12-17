package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface PostRepo extends JpaRepository<Post, Long> {

    @Query("select p from Post p where p.active = true and p.type in :types order by p.isImportant desc, p.createdAt desc")
    List<Post> latest(@Param("types") Collection<String> types, Pageable p);

    @Query("select p from Post p where p.active = true and p.type in :types and p.isImportant = true order by p.createdAt desc")
    List<Post> important(@Param("types") Collection<String> types, Pageable p);

    @Query("select p from Post p where p.active = true and p.type = :type order by p.sortOrder asc, p.id desc")
    List<Post> ordered(@Param("type") String type, Pageable p);

    @Query("select p from Post p where p.active = true and p.type = 'gallery' order by p.eventDate desc, p.createdAt desc")
    List<Post> galleryLatest(Pageable p);

    @Query("select p from Post p where p.active = true and p.type = 'event' and (p.eventDate >= :today or p.endDate >= :today) order by p.eventDate asc")
    List<Post> upcomingEvents(@Param("today") LocalDate today, Pageable p);

    @Query("select p from Post p where p.active = true and p.type = 'event' order by p.eventDate desc")
    List<Post> allEvents();

    @Query("select p from Post p where p.active = true and p.type = 'ad' and (p.eventDate is null or p.eventDate <= :today) and (p.endDate is null or p.endDate >= :today) and (:position = '' or p.position = :position) order by p.sortOrder asc, p.createdAt desc")
    List<Post> activeAds(@Param("today") LocalDate today, @Param("position") String position);

    @Query("select p from Post p where p.active = true and p.type in :types and (:cat = '' or p.category = :cat) order by p.isImportant desc, p.sortOrder asc, p.createdAt desc")
    Page<Post> publicList(@Param("types") Collection<String> types, @Param("cat") String cat, Pageable p);

    @Query("select p from Post p where p.active = true and p.type = 'gallery' and (:cat = '' or p.category = :cat) order by p.eventDate desc, p.createdAt desc")
    Page<Post> galleryPage(@Param("cat") String cat, Pageable p);

    @Query("select p.category, count(p) from Post p where p.active = true and p.type = 'gallery' group by p.category")
    List<Object[]> galleryCounts();

    @Query("select p from Post p where p.active = true and p.type not in ('slide','ad') and (lower(p.titleEn) like lower(concat('%', :q, '%')) or p.titleMr like concat('%', :q, '%') or lower(p.bodyEn) like lower(concat('%', :q, '%')) or p.bodyMr like concat('%', :q, '%')) order by p.createdAt desc")
    List<Post> search(@Param("q") String q, Pageable p);

    @Query("select p from Post p where p.active = true and p.type = :type and p.id <> :id order by p.createdAt desc")
    List<Post> related(@Param("type") String type, @Param("id") Long id, Pageable p);

    @Query("select p from Post p where p.type in :types and (:q = '' or lower(p.titleEn) like lower(concat('%', :q, '%')) or p.titleMr like concat('%', :q, '%')) order by p.id desc")
    Page<Post> adminList(@Param("types") Collection<String> types, @Param("q") String q, Pageable p);
}
