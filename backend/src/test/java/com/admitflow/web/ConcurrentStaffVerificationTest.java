package com.admitflow.web;

import com.admitflow.Application.DTO.DocumentResponse;
import com.admitflow.Application.DTO.ReviewDocumentRequest;
import com.admitflow.Application.Entity.ApplicantDocument;
import com.admitflow.Application.Entity.DocumentStatus;
import com.admitflow.Application.Entity.DocumentType;
import com.admitflow.Application.Repo.DocumentRepo;
import com.admitflow.Application.Service.DocumentService;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class ConcurrentDocumentReviewTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("admitflow_test")
                    .withUsername("admitflow")
                    .withPassword("admitflow");

    @DynamicPropertySource
    static void registerPgProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private AdmitFlowTestSeed testSeed;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private DocumentRepo documentRepo;

    @Test
    void twoStaffReviewSameDocumentConcurrently_onlyOneSucceeds() throws Exception {
        AdmitFlowTestSeed.SeededDocument seeded =
                testSeed.seedPendingDocument(DocumentType.MARKSHEETS);

        UserData staff1 = staffActor(seeded.institutionId(), "staff1@admitflow.test");
        UserData staff2 = staffActor(seeded.institutionId(), "staff2@admitflow.test");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Result> f1 = pool.submit(() -> runReview(ready, start,
                    seeded.applicationId(), seeded.docId(),
                    new ReviewDocumentRequest(DocumentStatus.VERIFIED, null), staff1));
            Future<Result> f2 = pool.submit(() -> runReview(ready, start,
                    seeded.applicationId(), seeded.docId(),
                    new ReviewDocumentRequest(DocumentStatus.REJECTED, "Blurry scan"), staff2));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            Result r1 = f1.get(10, TimeUnit.SECONDS);
            Result r2 = f2.get(10, TimeUnit.SECONDS);

            long okCount = Stream.of(r1, r2)
                    .filter(r -> r.response() != null)
                    .count();
            long conflictCount = Stream.of(r1, r2)
                    .filter(r -> r.error() != null && r.error().getMessage().startsWith("409:"))
                    .count();

            assertThat(okCount).isEqualTo(1);
            assertThat(conflictCount).isEqualTo(1);
        }

        ApplicantDocument finalDoc = documentRepo
                .findByDocIdAndApplicationId(seeded.docId(), seeded.applicationId())
                .orElseThrow();
        assertThat(finalDoc.getStatus()).isIn(DocumentStatus.VERIFIED, DocumentStatus.REJECTED);
    }

    private Result runReview(CountDownLatch ready, CountDownLatch start,
                             Long appId, Long docId, ReviewDocumentRequest req, UserData actor) {
        try {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return new Result(documentService.review(appId, docId, req, actor), null);
        } catch (GeneralException e) {
            return new Result(null, e);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private UserData staffActor(Long institutionId, String username) {
        return new UserData(new Users(institutionId, username, "password", Role.OFFICE_STAFF));
    }

    private record Result(DocumentResponse response, GeneralException error) {}
}