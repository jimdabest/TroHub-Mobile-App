package me.ihqqq.trohub.repository;


import me.ihqqq.trohub.entity.Room;
import me.ihqqq.trohub.enums.RoomStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface RoomRepository extends JpaRepository<Room, UUID> {
    List<Room> findAllByPropertyIdAndDeletedFalseOrderByCodeAsc(UUID propertyId);
    List<Room> findAllByPropertyIdAndStatusAndDeletedFalseOrderByCodeAsc(UUID propertyId, RoomStatus status);
    Optional<Room> findByIdAndPropertyIdAndDeletedFalse(UUID id, UUID propertyId);
    long countByPropertyIdAndDeletedFalse(UUID propertyId);
    long countByPropertyIdAndStatusAndDeletedFalse(UUID propertyId, RoomStatus status);

    boolean existsByPropertyIdAndCodeAndDeletedFalse(UUID propertyId, String code);
    boolean existsByPropertyIdAndCodeAndDeletedFalseAndIdNot(UUID propertyId, String code, UUID id);

    /** Dùng cho đồng bộ: gồm cả dòng đã xóa mềm (để báo cho client xóa). */
    List<Room> findAllByPropertyIdAndUpdatedAtAfter(UUID propertyId, Instant since);
    long countByDeletedFalse();
    @Query("select count(r) from Room r where r.deleted = false and r.property.deleted = false")
    long countAdminRooms();
    long countByStatusAndDeletedFalse(RoomStatus status);

    @Query("""
            select r from Room r
            where r.deleted = false and r.property.deleted = false
              and (:propertyId is null or r.property.id = :propertyId)
              and (:search = '' or lower(r.code) like concat('%', lower(:search), '%')
                or lower(coalesce(r.description, '')) like concat('%', lower(:search), '%')
                or lower(r.property.name) like concat('%', lower(:search), '%'))
              and (:status is null or r.status = :status)
            order by r.createdAt desc
            """)
    Page<Room> findAdminRooms(@Param("search") String search,
                              @Param("propertyId") UUID propertyId,
                              @Param("status") RoomStatus status,
                              Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"property"})
    Optional<Room> findByIdAndDeletedFalse(UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id and r.deleted = false")
    Optional<Room> findForAdminUpdate(@Param("id") UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from Room r join fetch r.property p
            where r.id = :id and p.id = :propertyId and r.deleted = false and p.deleted = false
            """)
    Optional<Room> findForContractCreate(@Param("id") UUID id, @Param("propertyId") UUID propertyId);
}