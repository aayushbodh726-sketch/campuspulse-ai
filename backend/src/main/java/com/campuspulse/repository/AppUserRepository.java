package com.campuspulse.repository;

import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID>, JpaSpecificationExecutor<AppUser> {

    @Override
    @EntityGraph(attributePaths = {"department"})
    Page<AppUser> findAll(Specification<AppUser> spec, Pageable pageable);

    Optional<AppUser> findByEmailIgnoreCase(String email);

    @Query("SELECT u FROM AppUser u LEFT JOIN FETCH u.department WHERE LOWER(u.email) = LOWER(:email)")
    Optional<AppUser> findByEmailWithDepartment(@Param("email") String email);

    @Query("SELECT u FROM AppUser u LEFT JOIN FETCH u.department WHERE u.id = :id")
    Optional<AppUser> findByIdWithDepartment(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"department"})
    Page<AppUser> findAllByOrderByCreatedAtDesc(Pageable pageable);

    boolean existsByEmailIgnoreCase(String email);

    List<AppUser> findByRole(UserRole role);

    List<AppUser> findByDepartmentIdAndRoleAndActiveTrue(UUID departmentId, UserRole role);

    long countByRole(UserRole role);

    long countByActiveTrue();

    long countByEmailVerifiedTrue();

    @Modifying
    @Query("UPDATE AppUser u SET u.welcomeEmailSentAt = :sentAt WHERE u.id = :userId AND u.welcomeEmailSentAt IS NULL")
    int markWelcomeEmailSentIfNull(@Param("userId") UUID userId, @Param("sentAt") Instant sentAt);
}
