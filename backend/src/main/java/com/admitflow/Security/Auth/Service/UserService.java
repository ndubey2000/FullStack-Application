package com.admitflow.Security.Auth.Service;

import com.admitflow.Exception.GeneralException;
import com.admitflow.Institute.DTO.InstitutionOption;
import com.admitflow.Institute.Repo.InstitutionRepo;
import com.admitflow.Redis.Service.CacheService;
import com.admitflow.Security.Auth.AuthErrors.AuthorizationFailureException;
import com.admitflow.Security.Auth.DTO.ChangePasswordRequest;
import com.admitflow.Security.Auth.DTO.ChangeRoleRequest;
import com.admitflow.Security.Auth.DTO.SelectInstitutionLoginRequest;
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
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final String REFRESH_TOKEN_KEY_PREFIX = "rt:user:";
    private static final String LOGIN_CHALLENGE_KEY_PREFIX = "auth:login-challenge:";
    private static final int MAX_SUPER_ADMINS = 1;

    private final UserRepo userRepo;
    private final CacheService cacheService;
    private final RefreshTokenService rtService;
    private final JWTService jwtService;
    private final CryptoService encoder;
    private final AuthenticationManager authManager;
    private final InstitutionRepo institutionRepo;
    private final Duration refreshTokenTtl;
    private final Duration accessTokenTtl;

    public UserService(
            UserRepo userRepo,
            CacheService cacheService,
            RefreshTokenService rtService,
            JWTService jwtService,
            CryptoService encoder,
            AuthenticationManager authManager,
            InstitutionRepo institutionRepo,
            @Value("${app.security.refresh-token-ttl:7d}") Duration refreshTokenTtl,
            @Value("${app.security.access-token-ttl:15m}") Duration accessTokenTtl) {
        this.userRepo = userRepo;
        this.cacheService = cacheService;
        this.rtService = rtService;
        this.jwtService = jwtService;
        this.encoder = encoder;
        this.authManager = authManager;
        this.institutionRepo = institutionRepo;
        this.refreshTokenTtl = refreshTokenTtl;
        this.accessTokenTtl = accessTokenTtl;
    }

    public List<Users> getAllStaff(UserData actor, Long requestedInstitutionId)
            throws AuthorizationFailureException, GeneralException {
        if (actor == null) {
            throw new AuthorizationFailureException("Missing actor context");
        }

        Long targetInstitutionId;
        if (actor.getRole() == Role.SUPER_ADMIN) {
            targetInstitutionId = requestedInstitutionId;
            if (targetInstitutionId == null) {
                throw new GeneralException("400:institutionId is required for SUPER_ADMIN");
            }
        } else {
            targetInstitutionId = actor.getInstitutionId();
            if (targetInstitutionId == null) {
                throw new AuthorizationFailureException("Missing actor institution context");
            }
            if (requestedInstitutionId != null && !Objects.equals(requestedInstitutionId, targetInstitutionId)) {
                throw new AuthorizationFailureException("Cross-tenant staff lookup is not allowed");
            }
        }

        return userRepo.findAllByInstitutionIdAndRoleNot(
                targetInstitutionId,
                Role.APPLICANT);
    }

    @Transactional
    public void registerStaff(SignUpDTO dto, UserData actor) throws GeneralException {
        if (actor == null) {
            throw new GeneralException("401:Unauthorized");
        }

        Long targetInstitutionId = dto.institutionId();
        if (targetInstitutionId == null && actor.getRole() == Role.ADMIN_STAFF) {
            targetInstitutionId = actor.getInstitutionId();
        }

        assertTenantAccess(actor, targetInstitutionId);

        if (targetInstitutionId == null) {
            throw new GeneralException("400:Institution is required to register staff");
        }
        if (!institutionRepo.existsById(targetInstitutionId)) {
            throw new GeneralException("404:Institute Not Found");
        }

        String normalizedEmail = dto.email().trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByInstitutionIdAndEmail(targetInstitutionId, normalizedEmail)) {
            log.warn("Rejected registration; duplicate email in institutionId={}", targetInstitutionId);
            throw new GeneralException("409:Email already exists");
        }

        String encodedPassword = encoder.encodeBcrypt(dto.password());
        Users user = new Users(
                targetInstitutionId,
                normalizedEmail,
                encodedPassword,
                Role.STAFF_USER);

        Users saved = userRepo.save(user);
        log.info("Registered userId={} institutionId={} role={}",
                saved.getUserId(), saved.getInstitutionId(), saved.getRole());
    }

    @Transactional
    public void registerApplicant(SignUpDTO dto) throws GeneralException {
        if (dto.institutionId() == null) {
            throw new GeneralException("400:Institution is required");
        }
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

        List<Users> candidates = userRepo.findAllByEmailIgnoreCase(normalizedEmail);
        List<Users> verified = candidates.stream()
                .filter(u -> encoder.matchesBcrypt(dto.password(), u.getPasswordHash()))
                .toList();

        if (verified.isEmpty()) {
            log.warn("Authentication failed for login attempt email={}", normalizedEmail);
            throw new AuthorizationFailureException("Incorrect email or password");
        }

        if (verified.size() == 1) {
            Users user = verified.getFirst();
            user.setLastLogin(Instant.now());
            userRepo.save(user);

            TokenDTO tokens = issueAndStoreTokens(user);
            log.info("User logged in userId={} institutionId={}", user.getUserId(), user.getInstitutionId());
            return tokens;
        }

        String challengeToken = UUID.randomUUID().toString();
        List<Long> allowedUserIds = verified.stream().map(Users::getUserId).toList();
        cacheService.put(loginChallengeKey(challengeToken), allowedUserIds, Duration.ofMinutes(5));

        List<Long> institutionIds = verified.stream()
                .map(Users::getInstitutionId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        List<InstitutionOption> options = institutionRepo.findAllById(institutionIds).stream()
                .map(inst -> new InstitutionOption(inst.getInstitutionId(), inst.getCode(), inst.getName()))
                .toList();

        return TokenDTO.selectionRequired(challengeToken, options);
    }

    @Transactional
    public TokenDTO selectInstitution(SelectInstitutionLoginRequest req) throws AuthorizationFailureException {
        if (req == null || req.challengeToken() == null || req.challengeToken().isBlank()
                || req.institutionId() == null) {
            throw new AuthorizationFailureException("Invalid institution selection");
        }

        List<Long> allowedUserIds = cacheService.getAndDelete(loginChallengeKey(req.challengeToken()), List.class)
                .map(list -> ((List<?>) list).stream()
                        .filter(Number.class::isInstance)
                        .map(n -> ((Number) n).longValue())
                        .toList())
                .orElse(null);

        if (allowedUserIds == null || allowedUserIds.isEmpty()) {
            throw new AuthorizationFailureException("Login challenge expired. Please sign in again.");
        }

        Users selected = userRepo.findAllById(allowedUserIds).stream()
                .filter(u -> Objects.equals(u.getInstitutionId(), req.institutionId()))
                .findFirst()
                .orElseThrow(() -> new AuthorizationFailureException("Invalid institution selection"));

        selected.setLastLogin(Instant.now());
        userRepo.save(selected);

        return issueAndStoreTokens(selected);
    }

    public TokenDTO refresh(String refreshToken) throws AuthorizationFailureException {
        if (refreshToken == null || refreshToken.isBlank() || rtService.isTokenExpired(refreshToken)) {
            log.warn("Rejected refresh; token missing or expired");
            throw new AuthorizationFailureException("Invalid Token");
        }

        final String email;
        final Long tokenUserId;
        final Long tokenInstitutionId;
        try {
            email = rtService.extractUserName(refreshToken);
            tokenUserId = rtService.extractUserId(refreshToken);
            tokenInstitutionId = rtService.extractInstitutionId(refreshToken);
        } catch (RuntimeException ex) {
            log.warn("Rejected refresh; malformed claims");
            throw new AuthorizationFailureException("Invalid Token");
        }

        Users user = resolveUserForRefresh(email, tokenUserId, tokenInstitutionId);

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

        log.info("Rotated refresh token userId={} institutionId={}", user.getUserId(), user.getInstitutionId());
        return issueAndStoreTokens(user);
    }

    private Users resolveUserForRefresh(String email, Long tokenUserId, Long tokenInstitutionId)
            throws AuthorizationFailureException {
        if (tokenUserId != null) {
            Users byId = userRepo.findById(tokenUserId)
                    .orElseThrow(() -> new AuthorizationFailureException("Invalid User"));
            if (email != null && !byId.getEmail().equalsIgnoreCase(email)) {
                log.warn("Refresh token email/uid mismatch uid={} email={}", tokenUserId, email);
                throw new AuthorizationFailureException("Invalid Token");
            }
            if (tokenInstitutionId != null && !Objects.equals(byId.getInstitutionId(), tokenInstitutionId)) {
                log.warn("Refresh token tenant/uid mismatch uid={} tid={}", tokenUserId, tokenInstitutionId);
                throw new AuthorizationFailureException("Invalid Token");
            }
            return byId;
        }

        if (email == null || email.isBlank()) {
            throw new AuthorizationFailureException("Invalid User");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        if (tokenInstitutionId != null) {
            return userRepo.findByInstitutionIdAndEmail(tokenInstitutionId, normalizedEmail)
                    .orElseThrow(() -> new AuthorizationFailureException("Invalid User"));
        }

        List<Users> matches = userRepo.findAllByEmailIgnoreCase(normalizedEmail);
        if (matches.size() != 1) {
            log.warn("Refresh rejected due to ambiguous or missing user for email={}", normalizedEmail);
            throw new AuthorizationFailureException("Invalid User");
        }
        return matches.getFirst();
    }

    private TokenDTO issueAndStoreTokens(Users user) {
        String accessToken = jwtService.generateToken(user.getEmail(), user.getUserId(), user.getInstitutionId());
        String refreshToken = rtService.generateToken(user.getEmail(), user.getUserId(), user.getInstitutionId());
        String refreshTokenHash = encoder.encodeSha256(refreshToken);

        cacheService.put(refreshTokenKey(user.getUserId()), refreshTokenHash, refreshTokenTtl);
        return TokenDTO.bearer(
                accessToken,
                refreshToken,
                accessTokenTtl.toSeconds(),
                user.getRole(),
                user.getInstitutionId());
    }

    public void endSession(UserDetails userDetails) throws AuthorizationFailureException {
        if (userDetails == null) {
            throw new AuthorizationFailureException("Invalid User");
        }

        List<Users> matches = userRepo.findAllByEmailIgnoreCase(userDetails.getUsername());
        if (matches.isEmpty()) {
            throw new AuthorizationFailureException("Invalid User");
        }

        for (Users user : matches) {
            cacheService.evict(refreshTokenKey(user.getUserId()));
        }
        log.info("Ended session and evicted Redis refresh token email={}", userDetails.getUsername());
    }

    private String refreshTokenKey(Long userId) {
        return REFRESH_TOKEN_KEY_PREFIX + userId;
    }

    private String loginChallengeKey(String challengeToken) {
        return LOGIN_CHALLENGE_KEY_PREFIX + challengeToken;
    }

    @Transactional(readOnly = false)
    public void changePassword(ChangePasswordRequest dto, UserData actor)
            throws GeneralException, AuthorizationFailureException {
        if (actor == null || actor.getUserId() == null) {
            throw new AuthorizationFailureException("Invalid User");
        }
        if (dto == null || dto.newPassword() == null || dto.newPassword().isBlank()) {
            throw new GeneralException("400:New password is required");
        }

        String requestedEmail = dto.email() == null ? null : dto.email().trim().toLowerCase(Locale.ROOT);
        boolean isSelf = requestedEmail == null
                || requestedEmail.isBlank()
                || requestedEmail.equalsIgnoreCase(actor.getUsername());

        Users target;

        if (isSelf) {
            if (dto.currentPassword() == null || dto.currentPassword().isBlank()) {
                throw new GeneralException("400:Current password is required");
            }
            target = userRepo.findById(actor.getUserId())
                    .orElseThrow(() -> new GeneralException("404:User not found"));
            if (!encoder.matchesBcrypt(dto.currentPassword(), target.getPasswordHash())) {
                log.warn("Invalid current password during self-service change actor={}", actor.getUsername());
                throw new AuthorizationFailureException("Current password is incorrect");
            }
        } else {
            target = resolveTargetByEmail(requestedEmail, actor);

            boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN;
            boolean isTenantAdmin = actor.getRole() == Role.ADMIN_STAFF
                    && target.getInstitutionId() != null
                    && target.getInstitutionId().equals(actor.getInstitutionId())
                    && target.getRole() != Role.SUPER_ADMIN;

            if (!isSuperAdmin && !isTenantAdmin) {
                log.warn("Unauthorized password change attempt actor={} target={}",
                        actor.getUsername(), target.getEmail());
                throw new AuthorizationFailureException("Not allowed to change this user's password");
            }
        }

        String encodedNewPassword = encoder.encodeBcrypt(dto.newPassword());
        int updated = userRepo.updatePasswordHashById(target.getUserId(), encodedNewPassword);
        if (updated == 0) {
            throw new GeneralException("404:User not found");
        }

        cacheService.evict(refreshTokenKey(target.getUserId()));
        log.info("Updated password and revoked session target={} actor={}",
                target.getEmail(), actor.getUsername());
    }

    @Transactional(readOnly = false)
    public void changeRole(ChangeRoleRequest request, UserData actor)
            throws GeneralException, AuthorizationFailureException {
        if (actor == null || actor.getUserId() == null) {
            throw new AuthorizationFailureException("Invalid User");
        }
        if (request == null || request.email() == null || request.email().isBlank()) {
            throw new GeneralException("400:Email is required");
        }
        if (request.role() == null) {
            throw new GeneralException("400:Role is required");
        }

        String targetEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Role newRole = request.role();

        Users target = resolveTargetByEmail(targetEmail, actor);

        Role currentRole = target.getRole();
        if (currentRole == newRole) {
            return;
        }

        boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN;
        boolean isTenantAdmin = actor.getRole() == Role.ADMIN_STAFF
                && target.getInstitutionId() != null
                && target.getInstitutionId().equals(actor.getInstitutionId());

        if (!isSuperAdmin && !isTenantAdmin) {
            log.warn("Unauthorized role change attempt actor={} target={}",
                    actor.getUsername(), target.getEmail());
            throw new AuthorizationFailureException("Not allowed to change roles");
        }

        if ((newRole == Role.SUPER_ADMIN || currentRole == Role.SUPER_ADMIN) && !isSuperAdmin) {
            throw new AuthorizationFailureException("Only SUPER_ADMIN can manage SUPER_ADMIN roles");
        }

        if (newRole == Role.SUPER_ADMIN && userRepo.countByRole(Role.SUPER_ADMIN) >= MAX_SUPER_ADMINS) {
            log.warn("Rejected SUPER_ADMIN promotion; cap reached target={}", target.getEmail());
            throw new GeneralException("409:Maximum number of SUPER_ADMIN accounts reached");
        }

        if (currentRole == Role.ADMIN_STAFF && newRole != Role.ADMIN_STAFF) {
            long adminCount = userRepo.countByInstitutionIdAndRole(target.getInstitutionId(), Role.ADMIN_STAFF);
            if (adminCount <= 1) {
                log.warn("Rejected ADMIN_STAFF demotion; last admin in institutionId={}", target.getInstitutionId());
                throw new GeneralException("409:At least one ADMIN_STAFF must remain in the institution");
            }
        }

        int updated = userRepo.updateRoleById(target.getUserId(), newRole);
        if (updated == 0) {
            throw new GeneralException("404:User not found");
        }

        cacheService.evict(refreshTokenKey(target.getUserId()));
        log.info("Updated role target={} from={} to={} actor={}",
                target.getEmail(), currentRole, newRole, actor.getUsername());
    }

    private Users resolveTargetByEmail(String normalizedEmail, UserData actor) throws GeneralException {
        if (actor.getRole() == Role.ADMIN_STAFF && actor.getInstitutionId() != null) {
            return userRepo.findByInstitutionIdAndEmail(actor.getInstitutionId(), normalizedEmail)
                    .orElseThrow(() -> new GeneralException("404:User not found"));
        }
        List<Users> matches = userRepo.findAllByEmailIgnoreCase(normalizedEmail);
        if (matches.isEmpty()) {
            throw new GeneralException("404:User not found");
        }
        if (matches.size() > 1) {
            throw new GeneralException("409:Email exists in multiple institutions; ambiguous target");
        }
        return matches.getFirst();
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