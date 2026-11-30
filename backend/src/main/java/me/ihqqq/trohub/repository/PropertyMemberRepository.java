package me.ihqqq.trohub.repository;


import me.ihqqq.trohub.entity.PropertyMember;
import me.ihqqq.trohub.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PropertyMemberRepository extends JpaRepository<PropertyMember, UUID> {
    long countByRoleAndUserDeletedFalse(me.ihqqq.trohub.enums.PropertyRole role);
    @Query("""
            select count(distinct m.user.id) from PropertyMember m
            where m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
              and m.user.deleted = false and m.property.deleted = false
            """)
    long countDistinctOwners();

    long countByPropertyIdAndRole(UUID propertyId, me.ihqqq.trohub.enums.PropertyRole role);

    long countByPropertyIdAndPropertyDeletedFalseAndRole(UUID propertyId, me.ihqqq.trohub.enums.PropertyRole role);
    long countByUserIdAndRoleAndPropertyDeletedFalse(UUID userId, me.ihqqq.trohub.enums.PropertyRole role);

    @Query("""
            select m from PropertyMember m join fetch m.user
            where m.property.id = :propertyId
              and m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
              and m.user.deleted = false and m.property.deleted = false
            """)
    List<PropertyMember> findOwnersByPropertyId(@Param("propertyId") UUID propertyId);
    @Query(value = """
            select distinct m.user from PropertyMember m
            where m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
              and m.user.deleted = false
              and m.property.deleted = false
              and (:search = '' or lower(m.user.username) like concat('%', lower(:search), '%')
                or lower(m.user.fullName) like concat('%', lower(:search), '%')
                or lower(coalesce(m.user.email, '')) like concat('%', lower(:search), '%')
                or coalesce(m.user.phone, '') like concat('%', :search, '%'))
            """,
            countQuery = """
            select count(distinct m.user.id) from PropertyMember m
            where m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
              and m.user.deleted = false and m.property.deleted = false
              and (:search = '' or lower(m.user.username) like concat('%', lower(:search), '%')
                or lower(m.user.fullName) like concat('%', lower(:search), '%')
                or lower(coalesce(m.user.email, '')) like concat('%', lower(:search), '%')
                or coalesce(m.user.phone, '') like concat('%', :search, '%'))
            """)
    Page<User> findAdminOwners(@Param("search") String search, Pageable pageable);
    Optional<PropertyMember> findByPropertyIdAndUserId(UUID propertyId, UUID userId);

    boolean existsByPropertyIdAndUserId(UUID propertyId, UUID userId);

    @Query("select m from PropertyMember m join fetch m.user where m.property.id = :propertyId order by m.createdAt")
    List<PropertyMember> findAllWithUser(@Param("propertyId") UUID propertyId);

    @Query("select m from PropertyMember m join fetch m.property p " +
            "where m.user.id = :userId and p.deleted = false order by p.name")
    List<PropertyMember> findAllActiveByUserId(@Param("userId") UUID userId);

    @Query("""
            select m from PropertyMember m join fetch m.property p
            where m.user.id = :userId and p.deleted = false
            order by p.name
            """)
    List<PropertyMember> findAllActiveMembershipsByUserId(@Param("userId") UUID userId);

    long countByUserIdAndPropertyDeletedFalse(UUID userId);

    long countByPropertyIdAndPropertyDeletedFalse(UUID propertyId);

    long countByPropertyIdAndRoleAndPropertyDeletedFalse(UUID propertyId, me.ihqqq.trohub.enums.PropertyRole role);

    @Query("""
            select m from PropertyMember m join fetch m.property p
            where m.user.id = :userId and m.user.deleted = false and p.deleted = false
              and m.role = me.ihqqq.trohub.enums.PropertyRole.OWNER
            order by p.name
            """)
    List<PropertyMember> findOwnedPropertiesByUserId(@Param("userId") UUID userId);
}