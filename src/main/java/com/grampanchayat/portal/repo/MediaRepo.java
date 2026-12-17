package com.grampanchayat.portal.repo;

import com.grampanchayat.portal.model.Media;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MediaRepo extends JpaRepository<Media, Long> {
    List<Media> findByPostIdOrderByIdAsc(Long postId);
    Optional<Media> findFirstByPostIdAndKindOrderByIdAsc(Long postId, String kind);
    long countByPostId(Long postId);
    void deleteByPostId(Long postId);
}
