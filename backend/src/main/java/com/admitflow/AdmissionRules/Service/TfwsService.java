package com.admitflow.AdmissionRules.Service;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TfwsService {

    private final BigDecimal maximumFamilyIncome;

    public TfwsService(
            @Value("${TFWS_MAX_FAMILY_INCOME:#{null}}")
            BigDecimal maximumFamilyIncome) {

        this.maximumFamilyIncome = maximumFamilyIncome;
    }

    public boolean qualifiesForTfws(
            boolean optedForTfws,
            BigDecimal verifiedAnnualFamilyIncome) {

        if (!optedForTfws) {
            return false;
        }

        if (maximumFamilyIncome == null
                || maximumFamilyIncome.signum() < 0) {
            return false;
        }

        if (verifiedAnnualFamilyIncome == null
                || verifiedAnnualFamilyIncome.signum() < 0) {
            return false;
        }

        return verifiedAnnualFamilyIncome
                .compareTo(maximumFamilyIncome) <= 0;
    }
}