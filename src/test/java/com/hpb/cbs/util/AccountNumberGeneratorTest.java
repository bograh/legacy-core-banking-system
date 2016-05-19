package com.hpb.cbs.util;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccountNumberGeneratorTest {

    @Test
    public void generatesTenDigits() {
        for (int i = 0; i < 100; i++) {
            String n = AccountNumberGenerator.generate();
            assertTrue(n, AccountNumberGenerator.isValidFormat(n));
            assertTrue(n.startsWith("100"));
        }
    }

    @Test
    public void rejectsBadFormats() {
        assertFalse(AccountNumberGenerator.isValidFormat(null));
        assertFalse(AccountNumberGenerator.isValidFormat("12345"));
        assertFalse(AccountNumberGenerator.isValidFormat("10020030AB"));
    }
}
