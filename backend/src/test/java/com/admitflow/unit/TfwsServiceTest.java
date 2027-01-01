package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.admitflow.AdmissionRules.Service.TfwsService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class TfwsServiceTest {

    private final TfwsService service =
            new TfwsService(new BigDecimal("800000"));

    @Test
    void qualifiesForTfws_acceptsOptedApplicantWithinIncomeLimit() {
        assertTrue(service.qualifiesForTfws(
                true, new BigDecimal("600000")));
    }

    @Test
    void qualifiesForTfws_refusesIncomeAboveLimit() {
        assertFalse(service.qualifiesForTfws(
                true, new BigDecimal("900000")));
    }

    @Test
    void qualifiesForTfws_requiresApplicantToOptIn() {
        assertFalse(service.qualifiesForTfws(
                false, new BigDecimal("400000")));
    }

    @Test
    void qualifiesForTfws_acceptsIncomeEqualToMaximumLimit() {
        assertTrue(service.qualifiesForTfws(
                true, new BigDecimal("800000")));
    }

    @Test
    void qualifiesForTfws_refusesMissingIncome() {
        assertFalse(service.qualifiesForTfws(true, null));
    }

    @Test
    void qualifiesForTfws_refusesNegativeIncome() {
        assertFalse(service.qualifiesForTfws(
                true, new BigDecimal("-1000")));
    }

    @Test
    void qualifiesForTfws_usesConfiguredIncomeLimit() {
        var customService =
                new TfwsService(new BigDecimal("500000"));

        assertFalse(customService.qualifiesForTfws(
                true, new BigDecimal("600000")));
    }

    @Test
    void qualifiesForTfws_refusesWhenIncomeLimitIsNotConfigured() {
        var unconfiguredService = new TfwsService(null);

        assertFalse(unconfiguredService.qualifiesForTfws(
                true, new BigDecimal("400000")));
    }
}