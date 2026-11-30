package me.ihqqq.trohub.repository;


import me.ihqqq.trohub.entity.Contract;
import org.springframework.data.jpa.repository.EntityGraph;
import me.ihqqq.trohub.enums.ContractStatus;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

@Repository
public interface ContractRepository extends JpaRepository<Contract, UUID> {
    long countByDeletedFalse();
    long countByStatusAndDeletedFalse(ContractStatus status);
    @Query("""
            select count(distinct c.room.id) from Contract c
            where c.status = :status and c.deleted = false
              and c.room.deleted = false and c.property.deleted = false
            """)
    long countDistinctRoomsByStatusAndDeletedFalse(@Param("status") ContractStatus status);
    @EntityGraph(attributePaths = {"tenant"})
    Optional<Contract> findFirstByRoomIdAndStatusAndDeletedFalseOrderByStartDateDesc(UUID roomId, ContractStatus status);
    List<Contract> findAllByPropertyIdAndDeletedFalseOrderByStartDateDesc(UUID propertyId);
    List<Contract> findAllByPropertyIdAndStatusAndDeletedFalseOrderByStartDateDesc(UUID propertyId, ContractStatus status);
    Optional<Contract> findByIdAndPropertyIdAndDeletedFalse(UUID id, UUID propertyId);
    @Query("""
            select c from Contract c
            join fetch c.room
            where c.property.id = :propertyId and c.status = :status and c.deleted = false
            """)
    List<Contract> findAllWithRoomByPropertyAndStatus(@Param("propertyId") UUID propertyId,
                                                      @Param("status") ContractStatus status);
    @Query("""
            select c from Contract c
            join fetch c.room
            join fetch c.property
            where c.tenant.id in :tenantIds and c.deleted = false and c.property.deleted = false
            order by c.startDate desc
            """)
    List<Contract> findAllForTenants(@Param("tenantIds") Collection<UUID> tenantIds);

    @Query("""
            select c from Contract c
            join fetch c.room
            where c.property.id = :propertyId and c.status = :status and c.deleted = false
              and c.endDate between :from and :to
            """)
    List<Contract> findEndedInPeriodWithRoom(@Param("propertyId") UUID propertyId,
                                             @Param("status") ContractStatus status,
                                             @Param("from") java.time.LocalDate from,
                                             @Param("to") java.time.LocalDate to);

    boolean existsByPropertyIdAndStatusAndDeletedFalse(UUID propertyId, ContractStatus status);
    boolean existsByRoomIdAndStatusAndDeletedFalse(UUID roomId, ContractStatus status);
    boolean existsByTenantIdAndStatusAndDeletedFalse(UUID tenantId, ContractStatus status);

    @Query("""
            select c from Contract c
            join fetch c.room
            join fetch c.tenant
            where c.property.id = :propertyId and c.updatedAt > :since
            """)
    List<Contract> findAllChangedSince(@Param("propertyId") UUID propertyId, @Param("since") Instant since);
}