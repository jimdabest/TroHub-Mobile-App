package me.ihqqq.trohub.repository;

import me.ihqqq.trohub.entity.Invoice;
import me.ihqqq.trohub.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    long countByDeletedFalse();

    @Query("""
            select count(i) from Invoice i
            where i.deleted = false or i.status = me.ihqqq.trohub.enums.InvoiceStatus.CANCELLED
            """)
    long countAdminInvoices();

    @Query(value = """
            select i from Invoice i
            join fetch i.property
            join fetch i.room
            left join fetch i.contract c
            left join fetch c.tenant t
            where (i.deleted = false or i.status = me.ihqqq.trohub.enums.InvoiceStatus.CANCELLED)
              and (:status is null or i.status = :status)
              and (:propertyId is null or i.property.id = :propertyId)
              and (:periodStart is null or (i.period >= :periodStart and i.period < :periodEnd))
              and (:search = '' or lower(coalesce(i.note, '')) like concat('%', lower(:search), '%')
                or lower(i.property.name) like concat('%', lower(:search), '%')
                or lower(i.room.code) like concat('%', lower(:search), '%')
                or lower(coalesce(t.fullName, '')) like concat('%', lower(:search), '%')
                or (:searchId is not null and i.id = :searchId)
                or exists (select m.id from PropertyMember m
                    where m.property.id = i.property.id
                      and m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
                      and (lower(m.user.fullName) like concat('%', lower(:search), '%')
                        or lower(m.user.username) like concat('%', lower(:search), '%'))))
            order by i.createdAt desc
            """,
            countQuery = """
            select count(i) from Invoice i
            join i.property p
            join i.room r
            left join i.contract c
            left join c.tenant t
            where (i.deleted = false or i.status = me.ihqqq.trohub.enums.InvoiceStatus.CANCELLED)
              and (:status is null or i.status = :status)
              and (:propertyId is null or p.id = :propertyId)
              and (:periodStart is null or (i.period >= :periodStart and i.period < :periodEnd))
              and (:search = '' or lower(coalesce(i.note, '')) like concat('%', lower(:search), '%')
                or lower(p.name) like concat('%', lower(:search), '%')
                or lower(r.code) like concat('%', lower(:search), '%')
                or lower(coalesce(t.fullName, '')) like concat('%', lower(:search), '%')
                or (:searchId is not null and i.id = :searchId)
                or exists (select m.id from PropertyMember m
                    where m.property.id = p.id
                      and m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
                      and (lower(m.user.fullName) like concat('%', lower(:search), '%')
                        or lower(m.user.username) like concat('%', lower(:search), '%'))))
            """)
    Page<Invoice> findAdminInvoices(@Param("search") String search,
                                    @Param("searchId") UUID searchId,
                                    @Param("status") InvoiceStatus status,
                                    @Param("propertyId") UUID propertyId,
                                    @Param("periodStart") LocalDate periodStart,
                                    @Param("periodEnd") LocalDate periodEnd,
                                    Pageable pageable);

    @EntityGraph(attributePaths = {"property", "room", "contract", "contract.tenant", "items"})
    Optional<Invoice> findByIdAndDeletedFalse(UUID id);

    @EntityGraph(attributePaths = {"property", "room", "contract", "contract.tenant", "items"})
    @Query("select i from Invoice i where i.id = :id and (i.deleted = false or i.status = me.ihqqq.trohub.enums.InvoiceStatus.CANCELLED)")
    Optional<Invoice> findAdminInvoiceById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id and i.deleted = false")
    Optional<Invoice> findAdminInvoiceForUpdate(@Param("id") UUID id);

    @Query("""
            select i from Invoice i
            join fetch i.room r
            where i.property.id = :propertyId and i.status in :statuses and i.deleted = false
            order by i.period desc, r.code asc
            """)
    List<Invoice> findAllByProperty(@Param("propertyId") UUID propertyId,
                                    @Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select i from Invoice i
            join fetch i.room r
            where i.property.id = :propertyId and i.period = :period
              and i.status in :statuses and i.deleted = false
            order by r.code asc
            """)
    List<Invoice> findAllByPropertyAndPeriod(@Param("propertyId") UUID propertyId,
                                             @Param("period") LocalDate period,
                                             @Param("statuses") Collection<InvoiceStatus> statuses);

    @EntityGraph(attributePaths = {"room", "items"})
    Optional<Invoice> findByIdAndPropertyIdAndDeletedFalse(UUID id, UUID propertyId);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id and i.property.id = :propertyId and i.deleted = false")
    Optional<Invoice> findForUpdate(@Param("id") UUID id, @Param("propertyId") UUID propertyId);

    boolean existsByIdAndPropertyIdAndDeletedFalse(UUID id, UUID propertyId);

    boolean existsByPropertyIdAndStatusInAndDeletedFalse(UUID propertyId, Collection<InvoiceStatus> statuses);

    interface InvoiceTotals {
        BigDecimal getTotal();   // null nếu kỳ chưa có hóa đơn nào
        BigDecimal getPaid();
    }

    @Query("""
            select sum(i.totalAmount) as total, sum(i.paidAmount) as paid
            from Invoice i
            where i.property.id = :propertyId and i.period = :period
              and i.status in :statuses and i.deleted = false
            """)
    InvoiceTotals sumTotalsByPeriod(@Param("propertyId") UUID propertyId,
                                    @Param("period") LocalDate period,
                                    @Param("statuses") Collection<InvoiceStatus> statuses);


    @Query("""
            select i from Invoice i
            join fetch i.room r
            where i.contract.tenant.id in :tenantIds and i.property.deleted = false and i.status in :statuses and i.deleted = false
            order by i.period desc, r.code asc
            """)
    List<Invoice> findAllForTenants(@Param("tenantIds") Collection<UUID> tenantIds,
                                    @Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select i from Invoice i
            join fetch i.room r
            where i.contract.tenant.id in :tenantIds and i.property.deleted = false and i.period = :period
              and i.status in :statuses and i.deleted = false
            order by r.code asc
            """)
    List<Invoice> findAllForTenantsAndPeriod(@Param("tenantIds") Collection<UUID> tenantIds,
                                             @Param("period") LocalDate period,
                                             @Param("statuses") Collection<InvoiceStatus> statuses);

    @EntityGraph(attributePaths = {"room", "items"})
    @Query("""
            select i from Invoice i
            where i.id = :id and i.contract.tenant.id in :tenantIds and i.property.deleted = false
              and i.status in :statuses and i.deleted = false
            """)
    Optional<Invoice> findDetailForTenants(@Param("id") UUID id,
                                           @Param("tenantIds") Collection<UUID> tenantIds,
                                           @Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select i.property.id from Invoice i
            where i.id = :id and i.contract.tenant.id in :tenantIds and i.property.deleted = false
              and i.status in :statuses and i.deleted = false
            """)
    Optional<UUID> findPropertyIdForTenants(@Param("id") UUID id,
                                            @Param("tenantIds") Collection<UUID> tenantIds,
                                            @Param("statuses") Collection<InvoiceStatus> statuses);

    interface PeriodTotals {
        LocalDate getPeriod();
        BigDecimal getTotal();
        BigDecimal getPaid();
    }

    @Query("""
            select i.period as period, sum(i.totalAmount) as total, sum(i.paidAmount) as paid
            from Invoice i
            where i.property.id = :propertyId and i.period between :from and :to
              and i.status in :statuses and i.deleted = false
            group by i.period
            order by i.period
            """)
    List<PeriodTotals> sumTotalsByPeriodRange(@Param("propertyId") UUID propertyId,
                                              @Param("from") LocalDate from, @Param("to") LocalDate to,
                                              @Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select count(i) as invoiceCount, sum(i.totalAmount - i.paidAmount) as amount
            from Invoice i
            where i.contract.id = :contractId and i.status in :statuses and i.deleted = false
            """)
    OverdueTotals sumOutstandingByContract(@Param("contractId") UUID contractId,
                                           @Param("statuses") Collection<InvoiceStatus> statuses);

    interface OverdueTotals {
        Long getInvoiceCount();
        BigDecimal getAmount();   // null nếu không có hóa đơn quá hạn
    }

    @Query("""
            select count(i) as invoiceCount, sum(i.totalAmount - i.paidAmount) as amount
            from Invoice i
            where i.property.id = :propertyId and i.status in :statuses and i.deleted = false
              and i.dueDate is not null and i.dueDate < :today
            """)
    OverdueTotals sumOverdue(@Param("propertyId") UUID propertyId, @Param("today") LocalDate today,
                             @Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select i.room.id from Invoice i
            where i.property.id = :propertyId and i.period = :period
              and i.deleted = false and i.status <> me.ihqqq.trohub.enums.InvoiceStatus.CANCELLED
            """)
    List<UUID> findInvoicedRoomIds(@Param("propertyId") UUID propertyId, @Param("period") LocalDate period);

    @Query("""
            select distinct i from Invoice i
            join fetch i.room
            left join fetch i.items
            where i.property.id = :propertyId and i.updatedAt > :since
            """)
    List<Invoice> findAllChangedSince(@Param("propertyId") UUID propertyId, @Param("since") Instant since);
}