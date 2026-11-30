package me.ihqqq.trohub.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import me.ihqqq.trohub.dto.request.*;
import me.ihqqq.trohub.dto.response.*;
import me.ihqqq.trohub.entity.*;
import me.ihqqq.trohub.enums.*;
import me.ihqqq.trohub.exception.AppException;
import me.ihqqq.trohub.exception.ErrorCode;
import me.ihqqq.trohub.mapper.InvoiceMapper;
import me.ihqqq.trohub.mapper.PaymentMapper;
import me.ihqqq.trohub.repository.*;
import me.ihqqq.trohub.constant.AppConstant;
import me.ihqqq.trohub.util.PagingUtils;
import me.ihqqq.trohub.util.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminService {

    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyMemberRepository propertyMemberRepository;
    private final RoomRepository roomRepository;
    private final TenantRepository tenantRepository;
    private final ContractRepository contractRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final InvoiceMapper invoiceMapper;
    private final PaymentMapper paymentMapper;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final ModerationFlagRepository moderationFlagRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public AdminOverviewResponse overview() {
        return AdminOverviewResponse.builder()
                .totalUsers(userRepository.countByDeletedFalse())
                .totalOwners(propertyMemberRepository.countDistinctOwners())
                .totalProperties(propertyRepository.countByDeletedFalse())
                .totalRooms(roomRepository.countAdminRooms())
                .activeRooms(contractRepository.countDistinctRoomsByStatusAndDeletedFalse(ContractStatus.ACTIVE))
                .totalInvoices(invoiceRepository.countAdminInvoices())
                .totalPayments(paymentRepository.countByDeletedFalse())
                .recordedPaymentAmount(paymentRepository.sumAmountsByDeletedFalse())
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> users(String search, Role role, Boolean enabled, int page, int size) {
        String query = normalizeSearch(search);
        Page<User> result = userRepository.findAdminUsers(query, role, enabled, PagingUtils.pageable(page, size));
        return PageResponse.from(result, this::toAdminUserResponse);
    }

    @Transactional
    public AdminUserResponse updateUser(UUID userId, AdminUserUpdateRequest request) {
        User user = findActiveUser(userId);
        String fullName = request.getFullName().trim();
        String email = normalizeOptional(request.getEmail());
        String phone = normalizeOptional(request.getPhone());

        if (email != null && userRepository.existsByEmailIgnoreCaseAndIdNotAndDeletedFalse(email, userId)) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_USED);
        }
        if (phone != null && userRepository.existsByPhoneAndIdNotAndDeletedFalse(phone, userId)) {
            throw new AppException(ErrorCode.PHONE_ALREADY_USED);
        }

        Map<String, Object> before = userProfile(user);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        userRepository.save(user);
        AdminUserResponse response = toAdminUserResponse(user);
        recordAudit("UPDATE_USER_PROFILE", "USER", userId.toString(), request.getReason(),
                before, userProfile(user));
        return response;
    }

    @Transactional
    public AdminUserResponse updatePlatformRole(UUID userId, AdminPlatformRoleRequest request) {
        User user = findActiveUser(userId);
        Role previousRole = user.getRole();
        Role requestedRole = request.getRole();
        if (previousRole == requestedRole) return toAdminUserResponse(user);

        UUID actorId = SecurityUtils.currentUserId();
        if (userId.equals(actorId)) throw new AppException(ErrorCode.ADMIN_SELF_CHANGE);
        if (previousRole == Role.ADMIN && requestedRole != Role.ADMIN
                && userRepository.findActiveAdminsForUpdate().size() <= 1) {
            throw new AppException(ErrorCode.ADMIN_LAST_ACTIVE);
        }

        user.setRole(requestedRole);
        userRepository.save(user);
        recordAudit("UPDATE_PLATFORM_ROLE", "USER", userId.toString(), request.getReason(),
                Map.of("role", previousRole.name()), Map.of("role", requestedRole.name()));
        return toAdminUserResponse(user);
    }

    @Transactional
    public AdminPropertyRoleResponse updatePropertyRole(UUID userId, UUID propertyId,
                                                        AdminPropertyRoleRequest request) {
        User user = findActiveUser(userId);
        Property property = propertyRepository.findForAdminUpdate(propertyId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPERTY_NOT_FOUND));
        PropertyMember member = propertyMemberRepository.findByPropertyIdAndUserId(propertyId, userId)
                .orElse(null);
        PropertyRole previousRole = member == null ? null : member.getRole();
        PropertyRole requestedRole = request.getRole();

        if (previousRole == PropertyRole.OWNER && requestedRole != PropertyRole.OWNER
                && propertyMemberRepository.countByPropertyIdAndRoleAndPropertyDeletedFalse(
                        propertyId, PropertyRole.OWNER) <= 1) {
            throw new AppException(ErrorCode.CANNOT_REMOVE_OWNER);
        }
        if (requestedRole == PropertyRole.OWNER
                && (previousRole != PropertyRole.OWNER)
                && propertyMemberRepository.countByPropertyIdAndRoleAndPropertyDeletedFalse(
                        propertyId, PropertyRole.OWNER) > 0) {
            throw new AppException(ErrorCode.ADMIN_OWNER_ALREADY_ASSIGNED);
        }
        if (previousRole == requestedRole) {
            return AdminPropertyRoleResponse.builder()
                    .propertyId(property.getId()).propertyName(property.getName()).role(requestedRole).build();
        }

        if (member == null) {
            member = new PropertyMember();
            member.setUser(user);
            member.setProperty(property);
        }
        member.setRole(requestedRole);
        propertyMemberRepository.save(member);
        recordAudit("UPDATE_PROPERTY_ROLE", "PROPERTY_MEMBER", propertyId + ":" + userId,
                request.getReason(), roleData(previousRole), roleData(requestedRole));
        return AdminPropertyRoleResponse.builder()
                .propertyId(property.getId()).propertyName(property.getName()).role(requestedRole).build();
    }

    @Transactional
    public AdminUserResponse setEnabled(UUID userId, AdminUserStatusRequest request) {
        User user = findActiveUser(userId);
        if (user.getRole() == Role.ADMIN && !request.isEnabled()) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        boolean previous = user.isEnabled();
        int updated = userRepository.updateEnabled(userId, request.isEnabled());
        if (updated != 1) throw new AppException(ErrorCode.INVALID_REQUEST);
        user.setEnabled(request.isEnabled());
        recordAudit("SET_USER_ENABLED", "USER", userId.toString(), request.getReason(),
                Map.of("enabled", previous), Map.of("enabled", request.isEnabled()));
        return toAdminUserResponse(user);
    }

    @Transactional
    public void deleteUser(UUID userId, AdminActionReasonRequest request) {
        User user = findActiveUser(userId);
        if (user.getRole() == Role.ADMIN) throw new AppException(ErrorCode.UNAUTHORIZED);
        if (propertyMemberRepository.countByUserIdAndPropertyDeletedFalse(userId) > 0) {
            throw new AppException(ErrorCode.ADMIN_DATA_HAS_RELATIONS);
        }
        int updated = userRepository.softDelete(userId);
        if (updated != 1) throw new AppException(ErrorCode.INVALID_REQUEST);
        recordAudit("SOFT_DELETE_USER", "USER", userId.toString(), request.getReason(),
                Map.of("deleted", false), Map.of("deleted", true));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminOwnerResponse> owners(String search, int page, int size) {
        String query = normalizeSearch(search);
        Page<User> result = propertyMemberRepository.findAdminOwners(query, PagingUtils.pageable(page, size));
        return PageResponse.from(result, user -> {
            List<PropertyMember> ownedProperties = propertyMemberRepository.findOwnedPropertiesByUserId(user.getId());
            long roomCount = ownedProperties.stream()
                    .mapToLong(member -> roomRepository.countByPropertyIdAndDeletedFalse(member.getProperty().getId()))
                    .sum();
            return AdminOwnerResponse.builder()
                    .id(user.getId()).username(user.getUsername()).fullName(user.getFullName())
                    .phone(user.getPhone()).email(user.getEmail()).enabled(user.isEnabled())
                    .propertyCount(ownedProperties.size()).roomCount(roomCount).createdAt(user.getCreatedAt()).build();
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminPropertyResponse> properties(String search, int page, int size) {
        String query = normalizeSearch(search);
        Page<Property> result = propertyRepository.findAdminProperties(query, PagingUtils.pageable(page, size));
        return PageResponse.from(result, this::toAdminPropertyResponse);
    }

    @Transactional(readOnly = true)
    public AdminPropertyDetailResponse property(UUID propertyId) {
        Property property = propertyRepository.findByIdAndDeletedFalse(propertyId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPERTY_NOT_FOUND));
        return toAdminPropertyDetail(property);
    }

    @Transactional
    public void deleteProperty(UUID propertyId, AdminActionReasonRequest request) {
        Property property = propertyRepository.findForAdminUpdate(propertyId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPERTY_NOT_FOUND));
        if (contractRepository.existsByPropertyIdAndStatusAndDeletedFalse(propertyId, ContractStatus.ACTIVE)
                || invoiceRepository.existsByPropertyIdAndStatusInAndDeletedFalse(propertyId,
                EnumSet.of(InvoiceStatus.DRAFT, InvoiceStatus.ISSUED, InvoiceStatus.PARTIALLY_PAID))) {
            throw new AppException(ErrorCode.ADMIN_PROPERTY_HAS_ACTIVE_DATA);
        }
        property.setDeleted(true);
        propertyRepository.save(property);
        recordAudit("SOFT_DELETE_PROPERTY", "PROPERTY", propertyId.toString(), request.getReason(),
                Map.of("deleted", false), Map.of("deleted", true));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminRoomResponse> rooms(String search, UUID propertyId, RoomStatus status, int page, int size) {
        String query = normalizeSearch(search);
        Page<Room> result = roomRepository.findAdminRooms(
                query, propertyId, status, PagingUtils.pageable(page, size));
        return PageResponse.from(result, this::toAdminRoomResponse);
    }

    @Transactional(readOnly = true)
    public AdminRoomResponse room(UUID roomId) {
        Room room = roomRepository.findByIdAndDeletedFalse(roomId)
                .filter(r -> !r.getProperty().isDeleted())
                .orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
        return toAdminRoomResponse(room);
    }

    @Transactional
    public void deleteRoom(UUID roomId, AdminActionReasonRequest request) {
        Room room = roomRepository.findForAdminUpdate(roomId)
                .filter(r -> !r.getProperty().isDeleted())
                .orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
        if (contractRepository.existsByRoomIdAndStatusAndDeletedFalse(roomId, ContractStatus.ACTIVE)) {
            throw new AppException(ErrorCode.ADMIN_ROOM_HAS_ACTIVE_CONTRACT);
        }
        room.setDeleted(true);
        roomRepository.save(room);
        recordAudit("SOFT_DELETE_ROOM", "ROOM", roomId.toString(), request.getReason(),
                Map.of("deleted", false), Map.of("deleted", true));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminInvoiceListResponse> invoices(String search, InvoiceStatus status, UUID propertyId,
                                                              String period, int page, int size) {
        String query = normalizeSearch(search);
        UUID searchId = tryParseUuid(query);
        LocalDate periodStart = null;
        LocalDate periodEnd = null;
        if (period != null && !period.isBlank()) {
            try {
                YearMonth month = YearMonth.parse(period);
                periodStart = month.atDay(1);
                periodEnd = month.plusMonths(1).atDay(1);
            } catch (DateTimeParseException ex) {
                throw new AppException(ErrorCode.INVALID_REQUEST);
            }
        }
        Page<Invoice> result = invoiceRepository.findAdminInvoices(
                query, searchId, status, propertyId, periodStart, periodEnd, PagingUtils.pageable(page, size));
        return PageResponse.from(result, this::toAdminInvoiceListResponse);
    }

    @Transactional(readOnly = true)
    public AdminInvoiceDetailResponse invoice(UUID invoiceId) {
        Invoice invoice = invoiceRepository.findAdminInvoiceById(invoiceId)
                .orElseThrow(() -> new AppException(ErrorCode.INVOICE_NOT_FOUND));
        PropertyMember owner = propertyMemberRepository.findOwnersByPropertyId(invoice.getProperty().getId())
                .stream().findFirst().orElse(null);
        List<PaymentResponse> payments = paymentRepository.findAllByInvoiceIdAndDeletedFalseOrderByPaidAtDesc(invoiceId)
                .stream().map(paymentMapper::toResponse).toList();
        List<PaymentTransactionResponse> transactions = paymentTransactionRepository
                .findAllByInvoiceId(invoiceId).stream()
                .map(PaymentTransactionResponse::from).toList();
        return AdminInvoiceDetailResponse.builder()
                .invoice(invoiceMapper.toResponse(invoice))
                .propertyName(invoice.getProperty().getName())
                .ownerName(owner == null ? null : owner.getUser().getFullName())
                .ownerEmail(owner == null ? null : owner.getUser().getEmail())
                .ownerPhone(owner == null ? null : owner.getUser().getPhone())
                .tenantName(invoice.getContract() == null || invoice.getContract().getTenant() == null
                        ? null : invoice.getContract().getTenant().getFullName())
                .payments(payments)
                .paymentTransactions(transactions)
                .build();
    }

    @Transactional
    public void cancelInvoice(UUID invoiceId, AdminActionReasonRequest request) {
        Invoice invoice = invoiceRepository.findAdminInvoiceForUpdate(invoiceId)
                .orElseThrow(() -> new AppException(ErrorCode.INVOICE_NOT_FOUND));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) throw new AppException(ErrorCode.INVALID_REQUEST);
        if (invoice.getPaidAmount().signum() > 0
                || paymentRepository.existsByInvoiceIdAndDeletedFalse(invoiceId)) {
            throw new AppException(ErrorCode.INVOICE_HAS_PAYMENTS);
        }
        if (paymentTransactionRepository.existsByInvoiceIdAndStatusAndCreatedAtAfter(invoiceId,
                PaymentTransactionStatus.PENDING, Instant.now().minus(AppConstant.PENDING_PAYMENT_TTL))) {
            throw new AppException(ErrorCode.INVOICE_HAS_PENDING_PAYMENT);
        }
        InvoiceStatus previousStatus = invoice.getStatus();
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setDeleted(true);
        invoice.getItems().forEach(item -> item.setDeleted(true));
        invoiceRepository.save(invoice);
        recordAudit("CANCEL_INVOICE", "INVOICE", invoiceId.toString(), request.getReason(),
                Map.of("status", previousStatus.name(), "deleted", false),
                Map.of("status", InvoiceStatus.CANCELLED.name(), "deleted", true));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminAuditLog> auditLogs(int page, int size) {
        Page<AdminAuditLog> result = adminAuditLogRepository.findAllByOrderByCreatedAtDesc(
                PagingUtils.pageable(page, size));
        return PageResponse.from(result, log -> log);
    }

    @Transactional(readOnly = true)
    public PageResponse<ModerationFlag> moderationFlags(int page, int size) {
        Page<ModerationFlag> result = moderationFlagRepository.findAllByOrderByCreatedAtDesc(
                PagingUtils.pageable(page, size));
        return PageResponse.from(result, flag -> flag);
    }

    @Transactional
    public ModerationFlag resolveModeration(UUID flagId, String reason) {
        ModerationFlag flag = moderationFlagRepository.findById(flagId)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_REQUEST));
        if ("RESOLVED".equals(flag.getStatus())) return flag;
        flag.setStatus("RESOLVED");
        flag.setResolvedById(SecurityUtils.currentUserId());
        flag.setResolvedAt(Instant.now());
        flag.setReason(reason == null || reason.trim().isEmpty() ? flag.getReason() : reason.trim());
        recordAudit("RESOLVE_MODERATION", "MODERATION_FLAG", flagId.toString(), reason, null, null);
        return moderationFlagRepository.save(flag);
    }

    private AdminUserResponse toAdminUserResponse(User user) {
        List<AdminPropertyRoleResponse> propertyRoles = propertyMemberRepository
                .findAllActiveMembershipsByUserId(user.getId()).stream()
                .map(member -> AdminPropertyRoleResponse.builder()
                        .propertyId(member.getProperty().getId())
                        .propertyName(member.getProperty().getName())
                        .role(member.getRole())
                        .build())
                .toList();
        return AdminUserResponse.builder()
                .id(user.getId()).username(user.getUsername()).fullName(user.getFullName())
                .phone(user.getPhone()).email(user.getEmail()).role(user.getRole())
                .enabled(user.isEnabled()).createdAt(user.getCreatedAt()).updatedAt(user.getUpdatedAt())
                .propertyRoles(propertyRoles).build();
    }

    private AdminPropertyResponse toAdminPropertyResponse(Property property) {
        AdminPropertyDetailResponse detail = toAdminPropertyDetail(property);
        return AdminPropertyResponse.builder()
                .id(detail.getId()).name(detail.getName()).address(detail.getAddress())
                .description(detail.getDescription()).ownerUsername(detail.getOwnerUsername())
                .ownerFullName(detail.getOwnerFullName()).ownerEmail(detail.getOwnerEmail())
                .ownerPhone(detail.getOwnerPhone()).roomCount(detail.getRoomCount()).active(detail.isActive())
                .createdAt(detail.getCreatedAt()).updatedAt(detail.getUpdatedAt()).build();
    }

    private AdminPropertyDetailResponse toAdminPropertyDetail(Property property) {
        PropertyMember owner = propertyMemberRepository.findOwnersByPropertyId(property.getId())
                .stream().findFirst().orElse(null);
        User user = owner == null ? null : owner.getUser();
        return AdminPropertyDetailResponse.builder()
                .id(property.getId()).name(property.getName()).address(property.getAddress())
                .description(property.getDescription()).ownerUsername(user == null ? null : user.getUsername())
                .ownerFullName(user == null ? null : user.getFullName())
                .ownerEmail(user == null ? null : user.getEmail()).ownerPhone(user == null ? null : user.getPhone())
                .roomCount(roomRepository.countByPropertyIdAndDeletedFalse(property.getId()))
                .active(!property.isDeleted()).createdAt(property.getCreatedAt()).updatedAt(property.getUpdatedAt())
                .build();
    }

    private AdminRoomResponse toAdminRoomResponse(Room room) {
        Contract activeContract = contractRepository.findFirstByRoomIdAndStatusAndDeletedFalseOrderByStartDateDesc(
                room.getId(), ContractStatus.ACTIVE).orElse(null);
        return AdminRoomResponse.builder()
                .id(room.getId()).propertyId(room.getProperty().getId()).propertyName(room.getProperty().getName())
                .code(room.getCode()).block(room.getBlock()).floor(room.getFloor()).areaM2(room.getAreaM2())
                .price(room.getPrice()).status(room.getStatus()).description(room.getDescription())
                .activeContractId(activeContract == null ? null : activeContract.getId())
                .activeTenantName(activeContract == null ? null : activeContract.getTenant().getFullName())
                .activeContractStartDate(activeContract == null ? null : activeContract.getStartDate())
                .activeContractEndDate(activeContract == null ? null : activeContract.getEndDate())
                .createdAt(room.getCreatedAt()).updatedAt(room.getUpdatedAt()).build();
    }

    private AdminInvoiceListResponse toAdminInvoiceListResponse(Invoice invoice) {
        PropertyMember owner = propertyMemberRepository.findOwnersByPropertyId(invoice.getProperty().getId())
                .stream().findFirst().orElse(null);
        String tenantName = invoice.getContract() == null || invoice.getContract().getTenant() == null
                ? null : invoice.getContract().getTenant().getFullName();
        return AdminInvoiceListResponse.builder()
                .id(invoice.getId()).propertyId(invoice.getProperty().getId())
                .propertyName(invoice.getProperty().getName())
                .ownerName(owner == null ? null : owner.getUser().getFullName())
                .roomId(invoice.getRoom().getId()).roomCode(invoice.getRoom().getCode())
                .tenantName(tenantName).period(invoice.getPeriod()).issueDate(invoice.getIssueDate())
                .dueDate(invoice.getDueDate()).totalAmount(invoice.getTotalAmount())
                .paidAmount(invoice.getPaidAmount())
                .remainingAmount(invoice.getTotalAmount().subtract(invoice.getPaidAmount()))
                .status(invoice.getStatus()).overdue(invoice.isOverdue(LocalDate.now())).build();
    }

    private User findActiveUser(UUID userId) {
        return userRepository.findById(userId).filter(user -> !user.isDeleted())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
    }

    private Map<String, Object> userProfile(User user) {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("fullName", user.getFullName());
        profile.put("email", user.getEmail());
        profile.put("phone", user.getPhone());
        return profile;
    }

    private Map<String, Object> roleData(Enum<?> role) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("role", role == null ? null : role.name());
        return value;
    }

    private void recordAudit(String action, String targetType, String targetId, String reason,
                             Object beforeData, Object afterData) {
        AdminAuditLog log = new AdminAuditLog();
        UUID actorId = SecurityUtils.currentUserId();
        log.setActorId(actorId);
        userRepository.findById(actorId).ifPresent(actor -> log.setActorUsername(actor.getUsername()));
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setReason(reason == null ? null : reason.trim());
        log.setBeforeData(toJson(beforeData));
        log.setAfterData(toJson(afterData));
        adminAuditLogRepository.save(log);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize admin audit data", ex);
        }
    }

    private static String normalizeSearch(String search) {
        return search == null ? "" : search.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private static UUID tryParseUuid(String value) {
        if (value.isBlank()) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
