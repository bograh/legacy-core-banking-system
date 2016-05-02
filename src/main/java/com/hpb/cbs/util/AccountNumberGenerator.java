package com.hpb.cbs.util;

import java.util.Random;

public class AccountNumberGenerator {

    private static final Random RANDOM = new Random();

    private static final String BRANCH_PREFIX = "100";

    public static String generate() {
        StringBuilder sb = new StringBuilder(BRANCH_PREFIX);
        for (int i = 0; i < 7; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    public static boolean isValidFormat(String accountNumber) {
        return accountNumber != null && accountNumber.matches("\\d{10}");
    }

    public static String generateCustomerNumber() {
        return "C" + (100000 + RANDOM.nextInt(900000));
    }
}
