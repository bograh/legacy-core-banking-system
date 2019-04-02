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

    public static final String CHANNEL_BRANCH = "BRANCH";
    public static final String CHANNEL_API = "API";
    public static final String CHANNEL_BATCH = "BATCH";

    public static final String SYSTEM_USER = "system";

    // public static final String MAINFRAME_HOST = "mf01.hpb.local";
    // public static final int MAINFRAME_PORT = 3270;

    private Constants() {
    }
}
