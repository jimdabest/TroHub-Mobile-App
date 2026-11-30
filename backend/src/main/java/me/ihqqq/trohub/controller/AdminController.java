package me.ihqqq.trohub.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.ihqqq.trohub.dto.request.*;
import me.ihqqq.trohub.dto.response.*;
import me.ihqqq.trohub.entity.AdminAuditLog;
import me.ihqqq.trohub.entity.ModerationFlag;
import me.ihqqq.trohub.enums.InvoiceStatus;
import me.ihqqq.trohub.enums.Role;
import me.ihqqq.trohub.enums.RoomStatus;
import me.ihqqq.trohub.service.AdminService;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "Admin")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/overview")
    ApiResponse<AdminOverviewResponse> overview() {
        return ApiResponse.ok(adminService.overview());
    }

    @GetMapping("/users")
    ApiResponse<PageResponse<AdminUserResponse>> users(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.users(search, role, enabled, page, size));
    }

    @PatchMapping("/users/{userId}")
    ApiResponse<AdminUserResponse> updateUser(@PathVariable UUID userId,
                                               @RequestBody @Valid AdminUserUpdateRequest request) {
        return ApiResponse.ok(adminService.updateUser(userId, request));
    }

    @PatchMapping("/users/{userId}/role")
    ApiResponse<AdminUserResponse> updatePlatformRole(@PathVariable UUID userId,
                                                       @RequestBody @Valid AdminPlatformRoleRequest request) {
        return ApiResponse.ok(adminService.updatePlatformRole(userId, request));
    }

    @PatchMapping("/users/{userId}/properties/{propertyId}/role")
    ApiResponse<AdminPropertyRoleResponse> updatePropertyRole(@PathVariable UUID userId,
                                                               @PathVariable UUID propertyId,
                                                               @RequestBody @Valid AdminPropertyRoleRequest request) {
        return ApiResponse.ok(adminService.updatePropertyRole(userId, propertyId, request));
    }

    @PatchMapping("/users/{userId}/enabled")
    ApiResponse<AdminUserResponse> setEnabled(@PathVariable UUID userId,
                                               @RequestBody @Valid AdminUserStatusRequest request) {
        return ApiResponse.ok(adminService.setEnabled(userId, request));
    }

    @DeleteMapping("/users/{userId}")
    ApiResponse<Void> deleteUser(@PathVariable UUID userId,
                                 @RequestBody @Valid AdminActionReasonRequest request) {
        adminService.deleteUser(userId, request);
        return ApiResponse.ok("Đã xóa tài khoản khỏi dữ liệu hoạt động");
    }

    @GetMapping("/owners")
    ApiResponse<PageResponse<AdminOwnerResponse>> owners(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.owners(search, page, size));
    }

    @GetMapping("/properties")
    ApiResponse<PageResponse<AdminPropertyResponse>> properties(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.properties(search, page, size));
    }

    @GetMapping("/properties/{propertyId}")
    ApiResponse<AdminPropertyDetailResponse> property(@PathVariable UUID propertyId) {
        return ApiResponse.ok(adminService.property(propertyId));
    }

    @DeleteMapping("/properties/{propertyId}")
    ApiResponse<Void> deleteProperty(@PathVariable UUID propertyId,
                                     @RequestBody @Valid AdminActionReasonRequest request) {
        adminService.deleteProperty(propertyId, request);
        return ApiResponse.ok("Đã chuyển nhà trọ sang trạng thái đã xóa");
    }

    @GetMapping("/rooms")
    ApiResponse<PageResponse<AdminRoomResponse>> rooms(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false) UUID propertyId,
            @RequestParam(required = false) RoomStatus status,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.rooms(search, propertyId, status, page, size));
    }

    @GetMapping("/rooms/{roomId}")
    ApiResponse<AdminRoomResponse> room(@PathVariable UUID roomId) {
        return ApiResponse.ok(adminService.room(roomId));
    }

    @DeleteMapping("/rooms/{roomId}")
    ApiResponse<Void> deleteRoom(@PathVariable UUID roomId,
                                 @RequestBody @Valid AdminActionReasonRequest request) {
        adminService.deleteRoom(roomId, request);
        return ApiResponse.ok("Đã chuyển phòng sang trạng thái đã xóa");
    }

    @GetMapping("/invoices")
    ApiResponse<PageResponse<AdminInvoiceListResponse>> invoices(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) UUID propertyId,
            @RequestParam(required = false) String period,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.invoices(search, status, propertyId, period, page, size));
    }

    @GetMapping("/invoices/{invoiceId}")
    ApiResponse<AdminInvoiceDetailResponse> invoice(@PathVariable UUID invoiceId) {
        return ApiResponse.ok(adminService.invoice(invoiceId));
    }

    @PostMapping("/invoices/{invoiceId}/cancel")
    ApiResponse<Void> cancelInvoice(@PathVariable UUID invoiceId,
                                    @RequestBody @Valid AdminActionReasonRequest request) {
        adminService.cancelInvoice(invoiceId, request);
        return ApiResponse.ok("Đã hủy hóa đơn");
    }

    @GetMapping("/moderation")
    ApiResponse<PageResponse<ModerationFlag>> moderation(
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.moderationFlags(page, size));
    }

    @PatchMapping("/moderation/{flagId}/resolve")
    ApiResponse<ModerationFlag> resolveModeration(@PathVariable UUID flagId,
                                                   @RequestParam(required = false) String reason) {
        return ApiResponse.ok(adminService.resolveModeration(flagId, reason));
    }

    @GetMapping("/activity")
    ApiResponse<PageResponse<AdminAuditLog>> activity(
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.auditLogs(page, size));
    }
}
