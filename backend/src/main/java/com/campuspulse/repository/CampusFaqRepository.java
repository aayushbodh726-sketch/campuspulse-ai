package com.campuspulse.repository;

import com.campuspulse.entity.CampusFaq;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CampusFaqRepository extends JpaRepository<CampusFaq, UUID> {

    List<CampusFaq> findAllByOrderByCategoryAsc();
}
