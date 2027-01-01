package com.admitflow.AdmissionRules.Service;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MeritService {

    private static final Comparator<MeritCandidate> MERIT_ORDER =
            Comparator.comparing(
                    MeritCandidate::cetPercentile,
                    Comparator.reverseOrder())
            .thenComparing(
                    MeritCandidate::mathematicsPercentile,
                    Comparator.reverseOrder())
            .thenComparing(
                    MeritCandidate::physicsPercentile,
                    Comparator.reverseOrder())
            .thenComparing(MeritCandidate::dob);

    public List<MeritCandidate> sortByMerit(
            List<MeritCandidate> candidates) {

        return candidates.stream()
                .sorted(MERIT_ORDER)
                .toList();
    }
}