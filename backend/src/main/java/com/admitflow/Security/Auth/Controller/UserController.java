package com.admitflow.Security.Auth.Controller;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.admitflow.Security.Auth.AuthErrors.AuthorizationFailureException;
import com.admitflow.Security.Auth.DTO.ChangePasswordRequest;
import com.admitflow.Security.Auth.DTO.ChangeRoleRequest;
import com.admitflow.Security.Auth.DTO.SelectInstitutionLoginRequest;
import com.admitflow.Security.Auth.DTO.SignInDTO;
import com.admitflow.Security.Auth.DTO.SignUpDTO;
import com.admitflow.Security.Auth.DTO.StaffRegisteredDTO;
import com.admitflow.Security.Auth.DTO.TokenDTO;
import com.admitflow.Security.Auth.Model.UserData;
import com.admitflow.Security.Auth.Service.CookieService;
import com.admitflow.Security.Auth.Service.UserService;
import com.admitflow.Common.ApiResponse;
import com.admitflow.Exception.GeneralException;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
public class UserController {
        private final UserService service;
        private final CookieService cookieService;
        private final long maxAge;

        @Autowired
        public UserController(
                        UserService service,
                        CookieService cookieService,
                        @Value("${software.cookie.maxAge:36000000}") long maxAge) {
                this.service = service;
                this.maxAge = maxAge;
                this.cookieService = cookieService;
        }

        @PostMapping("/register/staff")
        @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN_STAFF')")
        public ResponseEntity<ApiResponse<String>> registerUserStaff(@AuthenticationPrincipal UserData actor,
                        @Valid @RequestBody SignUpDTO user) throws GeneralException {
                service.registerStaff(user, actor);
                ApiResponse<String> response = new ApiResponse<String>(true, "REGISTRATION SUCCESSFUL", "");
                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(response);
        }

        @PostMapping("/register/applicant")
        public ResponseEntity<ApiResponse<String>> registerUserApplicant(@Valid @RequestBody SignUpDTO user)
                        throws GeneralException {
                service.registerApplicant(user);
                ApiResponse<String> response = new ApiResponse<String>(true, "REGISTRATION SUCCESSFUL", "");
                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(response);
        }

        @PostMapping("/login")
        public ResponseEntity<ApiResponse<TokenDTO>> loginUser(@Valid @RequestBody SignInDTO user)
                        throws AuthorizationFailureException {
                TokenDTO dto = service.login(user);
                String message = dto.institutionSelectionRequired()
                                ? "Institution selection required"
                                : "Logged in";
                ApiResponse<TokenDTO> response = new ApiResponse<>(true, message, dto);

                ResponseEntity.BodyBuilder builder = ResponseEntity.ok();
                if (!dto.institutionSelectionRequired() && dto.refreshToken() != null) {
                        ResponseCookie cookie = cookieService.buildCookie(
                                        "refresh_token", dto.refreshToken(), Duration.ofMillis(maxAge), "/api/v1/auth");
                        builder.header(HttpHeaders.SET_COOKIE, cookie.toString());
                }
                return builder.body(response);
        }

        @PostMapping("/login/institution")
        public ResponseEntity<ApiResponse<TokenDTO>> selectLoginInstitution(
                        @Valid @RequestBody SelectInstitutionLoginRequest request)
                        throws AuthorizationFailureException {
                TokenDTO dto = service.selectInstitution(request);
                ApiResponse<TokenDTO> response = new ApiResponse<>(true, "Logged in", dto);

                ResponseEntity.BodyBuilder builder = ResponseEntity.ok();
                if (dto.refreshToken() != null) {
                        ResponseCookie cookie = cookieService.buildCookie(
                                        "refresh_token", dto.refreshToken(), Duration.ofMillis(maxAge), "/api/v1/auth");
                        builder.header(HttpHeaders.SET_COOKIE, cookie.toString());
                }
                return builder.body(response);
        }

        @PostMapping("/refresh")
        public ResponseEntity<ApiResponse<TokenDTO>> refreshUser(
                        @CookieValue(value = "refresh_token", required = false) String cookieToken)
                        throws AuthorizationFailureException {
                String token = (cookieToken != null && !cookieToken.isBlank())
                                ? cookieToken
                                : null;
                if (token == null || token.isBlank()) {
                        throw new AuthorizationFailureException("Missing refresh token");
                }
                TokenDTO dto = service.refresh(token);
                ApiResponse<TokenDTO> response = new ApiResponse<>(true, "Access Refreshed", dto);
                ResponseCookie cookie = cookieService.buildCookie("refresh_token", dto.refreshToken(),
                                Duration.ofMillis(maxAge), "/api/v1/auth");
                return ResponseEntity.ok()
                                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                                .body(response);
        }

        @PostMapping("/logout")
        public ResponseEntity<TokenDTO> logoutUser(@AuthenticationPrincipal UserDetails uds)
                        throws AuthorizationFailureException {
                service.endSession(uds);
                ResponseCookie cleared = cookieService.buildCookie("refresh_token", "", Duration.ZERO, "/api/v1/auth");
                return ResponseEntity.ok()
                                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                                .build();
        }

        @PatchMapping("/password")
        public ResponseEntity<ApiResponse<Void>> changePassword(
                        @Valid @RequestBody ChangePasswordRequest request,
                        @AuthenticationPrincipal UserData actor)
                        throws GeneralException, AuthorizationFailureException {
                service.changePassword(request, actor);
                return ResponseEntity.ok(ApiResponse.ok("Password updated", null));
        }

        @PatchMapping("/role")
        @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN_STAFF')")
        public ResponseEntity<ApiResponse<Void>> changeRole(
                        @Valid @RequestBody ChangeRoleRequest request,
                        @AuthenticationPrincipal UserData actor)
                        throws GeneralException, AuthorizationFailureException {
                service.changeRole(request, actor);
                return ResponseEntity.ok(ApiResponse.ok("Role updated", null));
        }

        @GetMapping("/staff")
        @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'PRINCIPAL', 'ACCOUNTS', 'OFFICE_STAFF', 'ADMIN_STAFF', 'STAFF_USER', 'ADMISSIONS_IN_CHARGE')")
        public ResponseEntity<List<StaffRegisteredDTO>> getAllStaff(
                        @RequestParam(required = false) Long institutionId,
                        @AuthenticationPrincipal UserData actor)
                        throws AuthorizationFailureException, GeneralException {
                List<StaffRegisteredDTO> staff = service.getAllStaff(actor, institutionId).stream()
                                .map(StaffRegisteredDTO::from)
                                .toList();

                return ResponseEntity.ok(staff);
        }
}
