package me.ihqqq.trohub.repository;


import me.ihqqq.trohub.entity.Property;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PropertyRepository extends JpaRepository<Property, UUID> {
    Optional<Property> findByIdAndDeletedFalse(UUID id);
    long countByDeletedFalse();

    @Query("""
            select p from Property p
            where p.deleted = false
              and (:search = '' or lower(p.name) like concat('%', lower(:search), '%')
                or lower(coalesce(p.address, '')) like concat('%', lower(:search), '%'))
            order by p.createdAt desc
            """)
    Page<Property> findAdminProperties(@Param("search") String search, Pageable pageable);
}