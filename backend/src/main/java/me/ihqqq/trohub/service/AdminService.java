package me.ihqqq.trohub.service;

import lombok.RequiredArgsConstructor;
import me.ihqqq.trohub.dto.request.AdminUserStatusRequest;
import me.ihqqq.trohub.dto.response.*;
import me.ihqqq.trohub.entity.*;
import me.ihqqq.trohub.enums.*;
import me.ihqqq.trohub.exception.AppException;
import me.ihqqq.trohub.exception.ErrorCode;
import me.ihqqq.trohub.mapper.InvoiceMapper;
import me.ihqqq.trohub.repository.*;
import me.ihqqq.trohub.util.PagingUtils;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminService {

    final UserRepository userRepository;
    final PropertyRepository propertyRepository;
    final PropertyMemberRepository propertyMemberRepository;
    final RoomRepository roomRepository;
    final TenantRepository tenantRepository;
    final ContractRepository contractRepository;
    final InvoiceRepository invoiceRepository;
    final InvoiceMapper invoiceMapper;
    final AdminAuditLogRepository adminAuditLogRepository;
    final ModerationFlagRepository moderationFlagRepository;

    @Transactional(readOnly = true)
    public AdminOverviewResponse overview() {
        return AdminOverviewResponse.builder()
                .totalUsers(userRepository.countByDeletedFalse())
                .totalOwners(propertyMemberRepository.countDistinctOwners())
                .lockedUsers(userRepository.countByDeletedFalseAndEnabledFalse())
                .totalTenants(tenantRepository.countByDeletedFalse())
                .totalProperties(propertyRepository.countByDeletedFalse())
                .totalRooms(roomRepository.countByDeletedFalse())
                .activeRooms(roomRepository.countByStatusAndDeletedFalse(RoomStatus.OCCUPIED))
                .totalContracts(contractRepository.countByDeletedFalse())
                .activeContracts(contractRepository.countByStatusAndDeletedFalse(ContractStatus.ACTIVE))
                .totalInvoices(invoiceRepository.countByDeletedFalse())
                .recordedRevenue(invoiceRepository.sumPaidAmount())
                .openModerationFlags(moderationFlagRepository.countByStatus("OPEN"))
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> users(String search, Role role, Boolean enabled, int page, int size) {
        String query = search == null ? "" : search.trim();
        Page<User> result = userRepository.findAdminUsers(query, role, enabled, PagingUtils.pageable(page, size));
        return PageResponse.from(result, u -> AdminUserResponse.builder()
                .id(u.getId()).username(u.getUsername()).fullName(u.getFullName())
                .phone(u.getPhone()).email(u.getEmail()).role(u.getRole())
                .enabled(u.isEnabled()).createdAt(u.getCreatedAt()).updatedAt(u.getUpdatedAt()).build());
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminOwnerResponse> owners(String search, int page, int size) {
        String query = search == null ? "" : search.trim();
        Page<User> result = propertyMemberRepository.findAdminOwners(query, PagingUtils.pageable(page, size));
        return PageResponse.from(result, u -> {
            long propertyCount = propertyMemberRepository.findAllActiveByUserId(u.getId()).size();
            long roomCount = propertyMemberRepository.findAllActiveByUserId(u.getId()).stream()
                    .mapToLong(m -> roomRepository.countByPropertyIdAndDeletedFalse(m.getProperty().getId())).sum();
            return AdminOwnerResponse.builder()
                    .id(u.getId()).username(u.getUsername()).fullName(u.getFullName())
                    .phone(u.getPhone()).email(u.getEmail()).enabled(u.isEnabled())
                    .propertyCount(propertyCount).roomCount(roomCount).createdAt(u.getCreatedAt()).build();
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminPropertyResponse> properties(String search, int page, int size) {
        String query = search == null ? "" : search.trim();
        Page<Property> result = propertyRepository.findAdminProperties(query, PagingUtils.pageable(page, size));
        return PageResponse.from(result, p -> {
            var owners = propertyMemberRepository.findOwnersByPropertyId(p.getId());
            var owner = owners.isEmpty() ? null : owners.get(0).getUser();
            return AdminPropertyResponse.builder()
                    .id(p.getId()).name(p.getName()).address(p.getAddress()).description(p.getDescription())
                    .ownerUsername(owner == null ? null : owner.getUsername())
                    .ownerFullName(owner == null ? null : owner.getFullName())
                    .roomCount(roomRepository.countByPropertyIdAndDeletedFalse(p.getId()))
                    .createdAt(p.getCreatedAt()).updatedAt(p.getUpdatedAt()).build();
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminRoomResponse> rooms(String search, RoomStatus status, int page, int size) {
        String query = search == null ? "" : search.trim();
        Page<Room> result = roomRepository.findAdminRooms(query, status, PagingUtils.pageable(page, size));
        return PageResponse.from(result, r -> AdminRoomResponse.builder()
                .id(r.getId()).propertyId(r.getProperty().getId()).propertyName(r.getProperty().getName())
                .code(r.getCode()).block(r.getBlock()).floor(r.getFloor()).areaM2(r.getAreaM2())
                .price(r.getPrice()).status(r.getStatus()).description(r.getDescription())
                .createdAt(r.getCreatedAt()).updatedAt(r.getUpdatedAt()).build());
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> invoices(String search, InvoiceStatus status, int page, int size) {
        String query = search == null ? "" : search.trim();
        Page<Invoice> result = invoiceRepository.findAdminInvoices(query, status, PagingUtils.pageable(page, size));
        return PageResponse.from(result, invoiceMapper::toResponse);
    }

    @Transactional
    public AdminUserResponse setEnabled(UUID userId, AdminUserStatusRequest request) {
        User user = userRepository.findById(userId)
                .filter(u -> !u.isDeleted())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        if (user.getRole() == Role.ADMIN) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        int updated = userRepository.updateEnabled(userId, request.isEnabled());
        if (updated != 1) throw new AppException(ErrorCode.INVALID_REQUEST);
        user.setEnabled(request.isEnabled());
        recordAudit("SET_USER_ENABLED", "USER", userId.toString(), null,
                "{\"enabled\":" + !request.isEnabled() + "}", "{\"enabled\":" + request.isEnabled() + "}");
        return AdminUserResponse.builder()
                .id(user.getId()).username(user.getUsername()).fullName(user.getFullName())
                .phone(user.getPhone()).email(user.getEmail()).role(user.getRole())
                .enabled(user.isEnabled()).createdAt(user.getCreatedAt()).updatedAt(user.getUpdatedAt()).build();
    }

    @Transactional
    public void deleteUser(UUID userId) {
        User user = userRepository.findById(userId)
                .filter(u -> !u.isDeleted())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        if (user.getRole() == Role.ADMIN) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (propertyMemberRepository.countByUserIdAndRoleAndPropertyDeletedFalse(userId, PropertyRole.OWNER) > 0) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        int updated = userRepository.softDelete(userId);
        if (updated != 1) throw new AppException(ErrorCode.INVALID_REQUEST);
        recordAudit("SOFT_DELETE_USER", "USER", userId.toString(), null,
                "{\"deleted\":false}", "{\"deleted\":true}");
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminAuditLog> auditLogs(int page, int size) {
        Page<AdminAuditLog> result = adminAuditLogRepository.findAllByOrderByCreatedAtDesc(PagingUtils.pageable(page, size));
        return PageResponse.from(result, log -> log);
    }

    @Transactional(readOnly = true)
    public PageResponse<ModerationFlag> moderationFlags(int page, int size) {
        Page<ModerationFlag> result = moderationFlagRepository.findAllByOrderByCreatedAtDesc(PagingUtils.pageable(page, size));
        return PageResponse.from(result, flag -> flag);
    }

    @Transactional
    public ModerationFlag resolveModeration(UUID flagId, String reason) {
        ModerationFlag flag = moderationFlagRepository.findById(flagId)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_REQUEST));
        if ("RESOLVED".equals(flag.getStatus())) return flag;
        flag.setStatus("RESOLVED");
        flag.setResolvedById(me.ihqqq.trohub.util.SecurityUtils.currentUserId());
        flag.setResolvedAt(java.time.Instant.now());
        flag.setReason(reason == null || reason.trim().isEmpty() ? flag.getReason() : reason.trim());
        recordAudit("RESOLVE_MODERATION", "MODERATION_FLAG", flagId.toString(), null, null, reason);
        return moderationFlagRepository.save(flag);
    }

    private void recordAudit(String action, String targetType, String targetId, String reason,
                             String beforeData, String afterData) {
        AdminAuditLog log = new AdminAuditLog();
        UUID actorId = me.ihqqq.trohub.util.SecurityUtils.currentUserId();
        log.setActorId(actorId);
        userRepository.findById(actorId).ifPresent(actor -> log.setActorUsername(actor.getUsername()));
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setReason(reason);
        log.setBeforeData(beforeData);
        log.setAfterData(afterData);
        adminAuditLogRepository.save(log);
    }
}
