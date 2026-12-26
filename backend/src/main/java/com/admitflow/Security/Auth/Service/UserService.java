package com.admitflow.Security.Auth.Service;

import com.admitflow.Exception.GeneralException;
import com.admitflow.Redis.Service.CacheService;
import com.admitflow.Security.Auth.AuthErrors.AuthorizationFailureException;
import com.admitflow.Security.Auth.DTO.ChangePasswordRequest;
import com.admitflow.Security.Auth.DTO.SignInDTO;
import com.admitflow.Security.Auth.DTO.SignUpDTO;
import com.admitflow.Security.Auth.DTO.TokenDTO;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import com.admitflow.Security.Auth.Repo.UserRepo;
import com.admitflow.Security.Cryptography.CryptoService;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final String REFRESH_TOKEN_KEY_PREFIX = "rt:user:";

    private final UserRepo userRepo;
    private final CacheService cacheService;
    private final RefreshTokenService rtService;
    private final JWTService jwtService;
    private final CryptoService encoder;
    private final AuthenticationManager authManager;
    private final Duration refreshTokenTtl;

    public UserService(
            UserRepo userRepo,
            CacheService cacheService,
            RefreshTokenService rtService,
            JWTService jwtService,
            CryptoService encoder,
            AuthenticationManager authManager,
            @Value("${app.security.refresh-token-ttl:7d}") Duration refreshTokenTtl) {
        this.userRepo = userRepo;
        this.cacheService = cacheService;
        this.rtService = rtService;
        this.jwtService = jwtService;
        this.encoder = encoder;
        this.authManager = authManager;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public void registerStaff(SignUpDTO dto, UserData actor) throws GeneralException {
        assertTenantAccess(actor, dto.institutionId());
        String normalizedEmail = dto.email().trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByInstitutionIdAndEmail(dto.institutionId(), normalizedEmail)) {
            log.warn("Rejected registration; duplicate email in institutionId={}", dto.institutionId());
            throw new GeneralException("409:Email already exists");
        }
        String encodedPassword = encoder.encodeBcrypt(dto.password());
        Users user = new Users(
                dto.institutionId(),
                normalizedEmail,
                encodedPassword,
                Role.STAFF_USER);

        Users saved = userRepo.save(user);
        log.info("Registered userId={} institutionId={} role={}",
                saved.getUserId(), saved.getInstitutionId(), saved.getRole());
    }

    @Transactional
    public void registerApplicant(SignUpDTO dto) throws GeneralException {
        String normalizedEmail = dto.email().trim().toLowerCase(Locale.ROOT);

        if (userRepo.existsByInstitutionIdAndEmail(dto.institutionId(), normalizedEmail)) {
            log.warn("Rejected registration; duplicate email in institutionId={}", dto.institutionId());
            throw new GeneralException("409:Email already exists");
        }

        String encodedPassword = encoder.encodeBcrypt(dto.password());
        Users user = new Users(
                dto.institutionId(),
                normalizedEmail,
                encodedPassword,
                Role.APPLICANT);

        Users saved = userRepo.save(user);
        log.info("Registered userId={} institutionId={} role={}",
                saved.getUserId(), saved.getInstitutionId(), saved.getRole());
    }

    @Transactional
    public TokenDTO login(SignInDTO dto) throws AuthorizationFailureException {
        String normalizedEmail = dto.email().trim().toLowerCase(Locale.ROOT);

        Authentication auth = authManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, dto.password()));
        if (!auth.isAuthenticated()) {
            log.warn("Authentication failed for login attempt");
            throw new AuthorizationFailureException("Incorrect email or password");
        }

        Users user = userRepo.findByEmail(normalizedEmail)
                .orElseThrow(() -> new AuthorizationFailureException("Incorrect email or password"));

        user.setLastLogin(Instant.now());
        userRepo.save(user);

        log.info("User logged in userId={} institutionId={}", user.getUserId(), user.getInstitutionId());
        return issueAndStoreTokens(user);
    }

    public TokenDTO refresh(String refreshToken) throws AuthorizationFailureException {
        if (refreshToken == null || refreshToken.isBlank() || rtService.isTokenExpired(refreshToken)) {
            log.warn("Rejected refresh; token missing or expired");
            throw new AuthorizationFailureException("Invalid Token");
        }

        String email = rtService.extractUserName(refreshToken);
        Users user = userRepo.findByEmail(email)
                .orElseThrow(() -> new AuthorizationFailureException("Invalid User"));

        String incomingHash = encoder.encodeSha256(refreshToken);
        String storedHash = cacheService.get(refreshTokenKey(user.getUserId()), String.class)
                .orElseThrow(() -> {
                    log.warn("Refresh token missing or evicted in Redis userId={}", user.getUserId());
                    return new AuthorizationFailureException("Invalid Token");
                });

        if (!storedHash.equals(incomingHash)) {
            cacheService.evict(refreshTokenKey(user.getUserId()));
            log.warn("Refresh token mismatch; revoked session userId={}", user.getUserId());
            throw new AuthorizationFailureException("Invalid Token");
        }

        log.info("Rotated refresh token userId={}", user.getUserId());
        return issueAndStoreTokens(user);
    }

    public void endSession(UserDetails userDetails) throws AuthorizationFailureException {
        if (userDetails == null) {
            throw new AuthorizationFailureException("Invalid User");
        }

        Users user = userRepo.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new AuthorizationFailureException("Invalid User"));

        cacheService.evict(refreshTokenKey(user.getUserId()));
        log.info("Ended session and evicted Redis refresh token userId={}", user.getUserId());
    }

    private TokenDTO issueAndStoreTokens(Users user) {
        String accessToken = jwtService.generateToken(user.getEmail());
        String refreshToken = rtService.generateToken(user.getEmail());
        String refreshTokenHash = encoder.encodeSha256(refreshToken);

        cacheService.put(refreshTokenKey(user.getUserId()), refreshTokenHash, refreshTokenTtl);
        return new TokenDTO(
                accessToken,
                refreshToken,
                user.getRole(),
                user.getInstitutionId());
    }

    private String refreshTokenKey(Long userId) {
        return REFRESH_TOKEN_KEY_PREFIX + userId;
    }

    @Transactional(readOnly = false)
    public void changePassword(Long targetUserId, ChangePasswordRequest dto, UserData actor)
            throws GeneralException, AuthorizationFailureException {
        if (actor == null || actor.getUserId() == null) {
            throw new AuthorizationFailureException("Invalid User");
        }

        Users target = userRepo.findById(targetUserId)
                .orElseThrow(() -> new GeneralException("404:User not found"));

        boolean isSelf = actor.getUserId().equals(targetUserId);
        boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN;
        boolean isTenantAdmin = actor.getRole() == Role.ADMIN_STAFF
                && target.getInstitutionId() != null
                && target.getInstitutionId().equals(actor.getInstitutionId())
                && target.getRole() != Role.SUPER_ADMIN;

        if (!isSelf && !isSuperAdmin && !isTenantAdmin) {
            log.warn("Unauthorized password change attempt actorId={} targetUserId={}",
                    actor.getUserId(), targetUserId);
            throw new AuthorizationFailureException("Not allowed to change this user's password");
        }

        if (isSelf && !isSuperAdmin) {
            if (dto.currentPassword() == null || dto.currentPassword().isBlank()) {
                throw new GeneralException("400:Current password is required");
            }
            if (!encoder.matchesBcrypt(dto.currentPassword(), target.getPasswordHash())) {
                log.warn("Invalid current password during self-service change userId={}", targetUserId);
                throw new AuthorizationFailureException("Current password is incorrect");
            }
        }

        String encodedNewPassword = encoder.encodeBcrypt(dto.newPassword());
        int updated = userRepo.updatePasswordHashById(targetUserId, encodedNewPassword);
        if (updated == 0) {
            throw new GeneralException("404:User not found");
        }

        // Force re-login on all devices/sessions after password change
        cacheService.evict(refreshTokenKey(targetUserId));
        log.info("Updated password and revoked session targetUserId={} actorId={}",
                targetUserId, actor.getUserId());
    }

    @Transactional(readOnly = false)
    public void changeRole(Long targetUserId, Role newRole, UserData actor)
            throws GeneralException, AuthorizationFailureException {
        if (actor == null || actor.getUserId() == null) {
            throw new AuthorizationFailureException("Invalid User");
        }
        if (newRole == null) {
            throw new GeneralException("400:Role is required");
        }

        Users target = userRepo.findById(targetUserId)
                .orElseThrow(() -> new GeneralException("404:User not found"));

        Role currentRole = target.getRole();
        if (currentRole == newRole) {
            return;
        }

        boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN;
        boolean isTenantAdmin = actor.getRole() == Role.ADMIN_STAFF
                && target.getInstitutionId() != null
                && target.getInstitutionId().equals(actor.getInstitutionId());

        if (!isSuperAdmin && !isTenantAdmin) {
            log.warn("Unauthorized role change attempt actorId={} targetUserId={}",
                    actor.getUserId(), targetUserId);
            throw new AuthorizationFailureException("Not allowed to change roles");
        }

        // Only SUPER_ADMIN can assign or touch SUPER_ADMIN roles
        if ((newRole == Role.SUPER_ADMIN || currentRole == Role.SUPER_ADMIN) && !isSuperAdmin) {
            throw new AuthorizationFailureException("Only SUPER_ADMIN can manage SUPER_ADMIN roles");
        }

        // Invariant 1: At most 1 SUPER_ADMIN platform-wide
        if (newRole == Role.SUPER_ADMIN && userRepo.countByRole(Role.SUPER_ADMIN) >= 1) {
            log.warn("Rejected SUPER_ADMIN promotion; singleton already exists targetUserId={}", targetUserId);
            throw new GeneralException("409:Only one SUPER_ADMIN is allowed");
        }

        // Invariant 2: At least 1 ADMIN_STAFF per institution
        if (currentRole == Role.ADMIN_STAFF && newRole != Role.ADMIN_STAFF) {
            long adminCount = userRepo.countByInstitutionIdAndRole(target.getInstitutionId(), Role.ADMIN_STAFF);
            if (adminCount <= 1) {
                log.warn("Rejected ADMIN_STAFF demotion; last admin in institutionId={}", target.getInstitutionId());
                throw new GeneralException("409:At least one ADMIN_STAFF must remain in the institution");
            }
        }

        int updated = userRepo.updateRoleById(targetUserId, newRole);
        if (updated == 0) {
            throw new GeneralException("404:User not found");
        }

        cacheService.evict(refreshTokenKey(targetUserId));
        log.info("Updated role targetUserId={} from={} to={} actorId={}",
                targetUserId, currentRole, newRole, actor.getUserId());
    }
     private void assertTenantAccess(UserData actor, Long targetInstitutionId) throws GeneralException {
        if (actor == null) {
            throw new GeneralException("401:Unauthorized");
        }
        if (actor.getRole() == Role.ADMIN_STAFF) {
            if (actor.getInstitutionId() == null || !Objects.equals(actor.getInstitutionId(), targetInstitutionId)) {
                throw new GeneralException("404:Institute Not Found");
            }
        }
    }
}