package com.hpb.cbs.util;

import java.math.BigDecimal;

/**
 * Global constants.
 * TODO: move these into application.properties / config server (CBS-1102)
 */
public class Constants {

    public static final String BANK_CODE = "HPB";
    public static final String DEFAULT_CURRENCY = "USD";

    public static final BigDecimal OVERDRAFT_FEE = new BigDecimal("35.00");
    public static final BigDecimal MIN_OPENING_BALANCE_SAVINGS = new BigDecimal("100.00");
    public static final BigDecimal MAX_SINGLE_WITHDRAWAL = new BigDecimal("10000.00");

    public static final int DAYS_IN_YEAR = 365;

    // term deposits (rate card approved by ALCO, Sept 2019)
    public static final BigDecimal TD_MINIMUM = new BigDecimal("1000.00");
    public static final BigDecimal TD_EARLY_BREAK_PENALTY_RATE = new BigDecimal("0.0100");

    // loans: early payoff (CBS-2497). Fee on the principal repaid early, waived in the last 3 months
    public static final BigDecimal LOAN_EARLY_REPAYMENT_FEE_RATE = new BigDecimal("0.0100");
    public static final int LOAN_EARLY_REPAYMENT_FEE_FREE_MONTHS = 3;

    // maker-checker (IA-2021-07)
    public static final BigDecimal APPROVAL_THRESHOLD = new BigDecimal("5000.00");

    // AML
    public static final BigDecimal LARGE_CASH_THRESHOLD = new BigDecimal("10000.00");

    // payments
    public static final BigDecimal EXTERNAL_PAYMENT_FEE = new BigDecimal("1.50");

    // new payees (CBS-2491, FR-2026-15): small payments only for the first 24 hours
    public static final int PAYEE_COOLING_OFF_HOURS = 24;
    public static final BigDecimal NEW_PAYEE_LIMIT = new BigDecimal("500.00");

    // bulk payments (CBS-2511)
    public static final BigDecimal BULK_PAYMENT_FEE = new BigDecimal("0.50");
    public static final int BULK_MAX_LINES = 500;

    public static final String CHANNEL_BRANCH = "BRANCH";
    public static final String CHANNEL_API = "API";
    public static final String CHANNEL_BATCH = "BATCH";

    public static final String SYSTEM_USER = "system";

    // public static final String MAINFRAME_HOST = "mf01.hpb.local";
    // public static final int MAINFRAME_PORT = 3270;

    private Constants() {
    }
}
