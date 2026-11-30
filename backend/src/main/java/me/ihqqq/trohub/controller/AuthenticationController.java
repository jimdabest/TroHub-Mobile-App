package me.ihqqq.trohub.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import me.ihqqq.trohub.dto.request.AuthenticationRequest;
import me.ihqqq.trohub.dto.request.GoogleLoginRequest;
import me.ihqqq.trohub.dto.request.IntrospectRequest;
import me.ihqqq.trohub.dto.request.LogoutRequest;
import me.ihqqq.trohub.dto.request.RefreshRequest;
import me.ihqqq.trohub.dto.response.ApiResponse;
import me.ihqqq.trohub.dto.response.AuthenticationResponse;
import me.ihqqq.trohub.dto.response.IntrospectResponse;
import me.ihqqq.trohub.service.AuthenticationService;
import me.ihqqq.trohub.util.ClientIpUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Authentication")
@SecurityRequirements
public class AuthenticationController {

    AuthenticationService authenticationService;

    @PostMapping("/token")
    ApiResponse<AuthenticationResponse> authenticate(@RequestBody @Valid AuthenticationRequest request,
                                                     HttpServletRequest http) {
        return ApiResponse.ok(authenticationService.authenticate(request, ClientIpUtils.resolve(http)));
    }

    @PostMapping("/google")
    ApiResponse<AuthenticationResponse> authenticateGoogle(@RequestBody @Valid GoogleLoginRequest request) {
        return ApiResponse.ok(authenticationService.authenticateGoogle(request));
    }

    @PostMapping("/introspect")
    ApiResponse<IntrospectResponse> introspect(@RequestBody IntrospectRequest request) {
        return ApiResponse.ok(authenticationService.introspect(request));
    }

    @PostMapping("/refresh")
    ApiResponse<AuthenticationResponse> refresh(@RequestBody RefreshRequest request) {
        return ApiResponse.ok(authenticationService.refreshToken(request));
    }

    @PostMapping("/logout")
    ApiResponse<Void> logout(@RequestBody LogoutRequest request) {
        authenticationService.logout(request);
        return ApiResponse.ok("Đã đăng xuất");
    }
}