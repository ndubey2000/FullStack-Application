package com.admitflow.Application.Service;

import com.admitflow.Application.DTO.ApplicationResponse;
import com.admitflow.Application.DTO.SubmitApplicationRequest;
import com.admitflow.Application.Entity.Applicant;
import com.admitflow.Application.Entity.Application;
import com.admitflow.Application.Repo.ApplicantRepo;
import com.admitflow.Application.Repo.ApplicationRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ApplicationService {

    private final ApplicantRepo applicantRepo;
    private final ApplicationRepo applicationRepo;

    public ApplicationService(ApplicantRepo applicantRepo, ApplicationRepo applicationRepo) {
        this.applicantRepo = applicantRepo;
        this.applicationRepo = applicationRepo;
    }

    @Transactional
    public ApplicationResponse submit(SubmitApplicationRequest request, UserData actor) throws GeneralException {
        Long institutionId = actor.getInstitutionId();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String cetRollNo = request.cetRollNo().trim().toUpperCase(Locale.ROOT);

        if (!email.equals(actor.getUsername())) {
            throw new GeneralException("400:Use the email address you registered with");
        }
        if (applicantRepo.existsByInstitutionIdAndEmail(institutionId, email)) {
            throw new GeneralException("409:You have already submitted an application");
        }
        if (applicantRepo.existsByInstitutionIdAndMobile(institutionId, request.mobile())) {
            throw new GeneralException("409:This mobile number is already used in another application");
        }
        if (applicantRepo.existsByInstitutionIdAndCetRollNo(institutionId, cetRollNo)) {
            throw new GeneralException("409:This CET roll number is already used in another application");
        }

        Applicant applicant = applicantRepo.save(new Applicant(
                institutionId, request.name().trim(), request.dob(), request.mobile(), email, cetRollNo));

        String applicationNo = String.format("APP%06d", applicant.getApplicantId());
        Application application = applicationRepo.save(new Application(
                institutionId, applicant.getApplicantId(), applicationNo, request.category()));

        return ApplicationResponse.from(application, applicant);
    }

    public List<ApplicationResponse> listForStaff(UserData actor) {
        List<Application> applications =
                applicationRepo.findByInstitutionIdOrderByApplicationIdDesc(actor.getInstitutionId());
        Map<Long, Applicant> applicants = applicantRepo
                .findAllById(applications.stream().map(Application::getApplicantId).toList())
                .stream()
                .collect(Collectors.toMap(Applicant::getApplicantId, Function.identity()));

        return applications.stream()
                .map(application -> ApplicationResponse.from(
                        application, applicants.get(application.getApplicantId())))
                .toList();
    }

        // Returns null when this applicant has not submitted anything yet
    public ApplicationResponse findMine(UserData actor) {
        return applicantRepo.findByInstitutionIdAndEmail(actor.getInstitutionId(), actor.getUsername())
                .flatMap(applicant -> applicationRepo.findByApplicantId(applicant.getApplicantId())
                        .map(application -> ApplicationResponse.from(application, applicant)))
                .orElse(null);
    }

    public ApplicationResponse findById(Long applicationId, UserData actor) throws GeneralException {
        Application application = applicationRepo
                .findByApplicationIdAndInstitutionId(applicationId, actor.getInstitutionId())
                .orElseThrow(() -> new GeneralException("404:Application not found"));
        Applicant applicant = applicantRepo.findById(application.getApplicantId())
                .orElseThrow(() -> new GeneralException("404:Application not found"));

        if (actor.getRole() == Role.APPLICANT && !actor.getUsername().equals(applicant.getEmail())) {
            throw new GeneralException("404:Application not found");
        }
        return ApplicationResponse.from(application, applicant);
    }
}