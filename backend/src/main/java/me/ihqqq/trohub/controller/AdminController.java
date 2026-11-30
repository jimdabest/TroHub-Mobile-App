package me.ihqqq.trohub.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.ihqqq.trohub.dto.request.AdminUserStatusRequest;
import me.ihqqq.trohub.dto.response.*;
import me.ihqqq.trohub.enums.InvoiceStatus;
import me.ihqqq.trohub.enums.Role;
import me.ihqqq.trohub.enums.RoomStatus;
import me.ihqqq.trohub.service.AdminService;
import me.ihqqq.trohub.entity.AdminAuditLog;
import me.ihqqq.trohub.entity.ModerationFlag;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "Admin")
public class AdminController {

    final AdminService adminService;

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

    @PatchMapping("/users/{userId}/enabled")
    ApiResponse<AdminUserResponse> setEnabled(@PathVariable UUID userId,
                                               @RequestBody @Valid AdminUserStatusRequest request) {
        return ApiResponse.ok(adminService.setEnabled(userId, request));
    }

    @DeleteMapping("/users/{userId}")
    ApiResponse<Void> deleteUser(@PathVariable UUID userId) {
        adminService.deleteUser(userId);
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

    @GetMapping("/rooms")
    ApiResponse<PageResponse<AdminRoomResponse>> rooms(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false) RoomStatus status,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.rooms(search, status, page, size));
    }

    @GetMapping("/invoices")
    ApiResponse<PageResponse<InvoiceResponse>> invoices(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(adminService.invoices(search, status, page, size));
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
