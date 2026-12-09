package com.campuspulse.repository;

import com.campuspulse.entity.TicketCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, UUID> {

    Optional<TicketCategory> findBySlug(String slug);

    Optional<TicketCategory> findByNameIgnoreCase(String name);

    @Query("SELECT c FROM TicketCategory c JOIN FETCH c.department ORDER BY c.name ASC")
    List<TicketCategory> findAllWithDepartment();

    boolean existsBySlug(String slug);

    boolean existsByNameIgnoreCase(String name);
}
