package me.ihqqq.trohub.repository;

import me.ihqqq.trohub.entity.User;
import me.ihqqq.trohub.enums.Role;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    long countByDeletedFalse();
    long countByDeletedFalseAndEnabledFalse();
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmailIgnoreCaseAndIdNotAndDeletedFalse(String email, UUID id);
    boolean existsByPhoneAndIdNotAndDeletedFalse(String phone, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role = me.ihqqq.trohub.enums.Role.ADMIN and u.enabled = true and u.deleted = false order by u.id")
    java.util.List<User> findActiveAdminsForUpdate();

    Optional<User> findFirstByEmailIgnoreCaseAndDeletedFalseOrderByCreatedAtAsc(String email);

    @Query("select u from User u where (lower(u.username) = lower(:login) or lower(coalesce(u.email, '')) = lower(:login)) and u.deleted = false")
    Optional<User> findByUsernameOrEmail(@Param("login") String login);

    @Modifying
    @Query("""
            update User u
            set u.password = :password
            where u.username = :username
              and u.role = :role
            """)
    int updatePasswordForRole(@Param("username") String username,
                              @Param("role") Role role,
                              @Param("password") String password);

    @Query("""
            select u from User u
            where u.deleted = false
              and (:search = '' or lower(u.username) like concat('%', lower(:search), '%')
                or lower(u.fullName) like concat('%', lower(:search), '%')
                or lower(coalesce(u.email, '')) like concat('%', lower(:search), '%')
                or coalesce(u.phone, '') like concat('%', :search, '%'))
              and (:role is null or u.role = :role)
              and (:enabled is null or u.enabled = :enabled)
            order by u.createdAt desc
            """)
    Page<User> findAdminUsers(@Param("search") String search,
                              @Param("role") Role role,
                              @Param("enabled") Boolean enabled,
                              Pageable pageable);

    @Modifying
    @Query("update User u set u.enabled = :enabled where u.id = :id and u.deleted = false")
    int updateEnabled(@Param("id") UUID id, @Param("enabled") boolean enabled);

    @Modifying
    @Query("update User u set u.deleted = true, u.enabled = false where u.id = :id and u.deleted = false")
    int softDelete(@Param("id") UUID id);
}