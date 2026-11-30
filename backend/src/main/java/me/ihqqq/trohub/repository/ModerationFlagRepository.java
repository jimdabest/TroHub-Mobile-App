package me.ihqqq.trohub.repository;

import me.ihqqq.trohub.entity.ModerationFlag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ModerationFlagRepository extends JpaRepository<ModerationFlag, UUID> {
    Page<ModerationFlag> findAllByOrderByCreatedAtDesc(Pageable pageable);
    long countByStatus(String status);
}
