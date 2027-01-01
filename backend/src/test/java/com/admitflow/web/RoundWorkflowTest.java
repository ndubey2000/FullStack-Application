package com.admitflow.web;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import com.admitflow.Allotment.DTO.AllotmentCandidate;
import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Service.RoundApprovalService;
import com.admitflow.Allotment.Service.RoundExecutionService;
import com.admitflow.Allotment.Service.RoundResultService;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class RoundWorkflowTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("admitflow_test")
                    .withUsername("admitflow")
                    .withPassword("admitflow");

    @DynamicPropertySource
    static void registerPgProperties(
            DynamicPropertyRegistry registry) {

        registry.add("spring.datasource.url",
                POSTGRES::getJdbcUrl);

        registry.add("spring.datasource.username",
                POSTGRES::getUsername);

        registry.add("spring.datasource.password",
                POSTGRES::getPassword);

        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RoundExecutionService executionService;

    @Autowired
    private RoundApprovalService approvalService;

    @Autowired
    private RoundResultService resultService;

    @Test
    void roundWorkflow_preservesResultsAndPublishesOnlyAfterApproval()
            throws GeneralException {

        String suffix = UUID.randomUUID().toString();

        Long institutionId = jdbc.queryForObject(
                "INSERT INTO institutions (code, name) "
                        + "VALUES (?, ?) RETURNING institution_id",
                Long.class, "TEST-" + suffix, "Test Institute");

        Long branchId = jdbc.queryForObject(
                "INSERT INTO branches "
                        + "(institution_id, code, name, intake) "
                        + "VALUES (?, ?, ?, ?) RETURNING branch_id",
                Long.class, institutionId, "CSE",
                "Computer Science", 2);

        Long roundId = jdbc.queryForObject(
                "INSERT INTO allotment_rounds "
                        + "(institution_id, status) "
                        + "VALUES (?, ?) RETURNING round_id",
                Long.class, institutionId, "DRAFT");

        jdbc.update(
                "INSERT INTO seat_matrix "
                        + "(branch_id, round_id, category, "
                        + "total_seats, vacant_seats) "
                        + "VALUES (?, ?, ?, ?, ?)",
                branchId, roundId, "OPEN", 2, 2);

        UserData admin = createActor(
                institutionId, "admin@test.example",
                Role.ADMIN_STAFF);

        UserData principal = createActor(
                institutionId, "principal@test.example",
                Role.PRINCIPAL);

        UserData applicant = createActor(
                institutionId, "applicant1@test.example",
                Role.APPLICANT);

        List<AllotmentCandidate> candidates = List.of(
                createCandidate(
                        institutionId, branchId, 1,
                        "96", "80", "80", "2008-06-28"),

                createCandidate(
                        institutionId, branchId, 2,
                        "95.50", "92", "94", "2007-06-28"),

                createCandidate(
                        institutionId, branchId, 3,
                        "95.50", "92", "94", "2008-06-28"),

                createCandidate(
                        institutionId, branchId, 4,
                        "95.50", "92", "89", "2007-06-28"),

                createCandidate(
                        institutionId, branchId, 5,
                        "95.50", "88", "95", "2007-06-28"));

        List<RoundResultResponse> first =
                executionService.runPrepared(
                        roundId, admin, candidates);

        List<AllotmentCandidate> reversed =
                new ArrayList<>(candidates);

        Collections.reverse(reversed);

        List<RoundResultResponse> second =
                executionService.runPrepared(
                        roundId, admin, reversed);

        // Same results even when the candidate order changes
        assertEquals(first, second);

        assertEquals(
                candidates.stream()
                        .map(candidate ->
                                candidate.meritCandidate()
                                        .applicationId())
                        .toList(),
                first.stream()
                        .map(RoundResultResponse::applicationId)
                        .toList());

        assertEquals(5, first.size());

        assertEquals(
                List.of(1, 2, 3, 4, 5),
                first.stream()
                        .map(RoundResultResponse::rank)
                        .toList());

        assertEquals("ALLOTTED", first.get(0).status());
        assertEquals("ALLOTTED", first.get(1).status());

        assertEquals("NOT_ALLOTTED", first.get(2).status());
        assertEquals("NOT_ALLOTTED", first.get(3).status());
        assertEquals("NOT_ALLOTTED", first.get(4).status());

        // Running twice creates no duplicate merit records
        assertEquals(5, jdbc.queryForObject(
                "SELECT COUNT(*) FROM merit_records "
                        + "WHERE round_id = ?",
                Integer.class, roundId));

        // Only two seats are allotted
        assertEquals(2, jdbc.queryForObject(
                "SELECT COUNT(*) FROM allotments "
                        + "WHERE round_id = ?",
                Integer.class, roundId));

        assertEquals(0, jdbc.queryForObject(
                "SELECT vacant_seats FROM seat_matrix "
                        + "WHERE round_id = ?",
                Integer.class, roundId));

        assertEquals("PROVISIONAL", jdbc.queryForObject(
                "SELECT status FROM allotment_rounds "
                        + "WHERE round_id = ?",
                String.class, roundId));

        // Applicant cannot see provisional results
        GeneralException hidden = assertThrows(
                GeneralException.class,
                () -> resultService.getResults(
                        roundId, applicant));

        assertTrue(hidden.getMessage().startsWith("404:"));

        // Administrator cannot approve the round
        GeneralException forbidden = assertThrows(
                GeneralException.class,
                () -> approvalService.approve(
                        roundId, admin));

        assertTrue(forbidden.getMessage().startsWith("403:"));

        // Principal approves the round
        var approval = approvalService.approve(
                roundId, principal);

        assertEquals("APPROVED", approval.status());

        assertEquals(
                principal.getUserId(),
                approval.approvedBy());

        assertNotNull(approval.approvedAt());

        // Approval is permanently recorded in the database
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_events "
                        + "WHERE institution_id = ? "
                        + "AND entity_id = ? "
                        + "AND actor_id = ? "
                        + "AND action = 'ROUND_APPROVED' "
                        + "AND created_at IS NOT NULL",
                Integer.class,
                institutionId,
                roundId,
                principal.getUserId()));

        // Applicant can now see only their own result
        List<RoundResultResponse> published =
                resultService.getResults(roundId, applicant);

        assertEquals(1, published.size());

        assertEquals(
                candidates.getFirst()
                        .meritCandidate().applicationId(),
                published.getFirst().applicationId());

        assertEquals("ALLOTTED",
                published.getFirst().status());
    }

    private UserData createActor(
            Long institutionId,
            String email,
            Role role) {

        Long userId = jdbc.queryForObject(
                "INSERT INTO user_data "
                        + "(institution_id, email, "
                        + "password_hash, role) "
                        + "VALUES (?, ?, ?, ?) RETURNING user_id",
                Long.class,
                institutionId,
                email,
                "test-only-placeholder",
                role.name());

        Users user = new Users(
                institutionId,
                email,
                "test-only-placeholder",
                role);

        user.setUserId(userId);

        return new UserData(user);
    }

    private AllotmentCandidate createCandidate(
            Long institutionId,
            Long branchId,
            int number,
            String cet,
            String mathematics,
            String physics,
            String dob) {

        LocalDate dateOfBirth = LocalDate.parse(dob);

        Long applicantId = jdbc.queryForObject(
                "INSERT INTO applicants "
                        + "(institution_id, name, dob, email, "
                        + "mobile, cet_roll_no) "
                        + "VALUES (?, ?, ?, ?, ?, ?) "
                        + "RETURNING applicant_id",
                Long.class,
                institutionId,
                "Test Applicant " + number,
                dateOfBirth,
                "applicant" + number + "@test.example",
                "900000000" + number,
                "CET-TEST-" + number);

        Long applicationId = jdbc.queryForObject(
                "INSERT INTO applications "
                        + "(institution_id, applicant_id, "
                        + "application_no, category, "
                        + "cet_percentile, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?) "
                        + "RETURNING application_id",
                Long.class,
                institutionId,
                applicantId,
                "APP-TEST-" + number,
                "OPEN",
                new BigDecimal(cet),
                "SUBMITTED");

        return new AllotmentCandidate(
                new MeritCandidate(
                        applicationId,
                        new BigDecimal(cet),
                        new BigDecimal(mathematics),
                        new BigDecimal(physics),
                        dateOfBirth),
                "OPEN",
                Set.of("OPEN"),
                List.of(branchId));
    }
}