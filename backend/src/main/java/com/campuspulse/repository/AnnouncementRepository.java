package com.campuspulse.repository;

import com.campuspulse.entity.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

    @EntityGraph(attributePaths = {"author"})
    Page<Announcement> findAllByOrderByPublishedAtDesc(Pageable pageable);
}
