package com.hpb.cbs.util;

import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MoneyUtilTest {

    @Test
    public void toMoneyWholeAmount() {
        assertEquals(new BigDecimal("100.00"), MoneyUtil.toMoney(100.0));
    }

    @Test
    public void toMoneyKeepsTwoDecimals() {
        assertEquals(new BigDecimal("75.25"), MoneyUtil.toMoney(75.25));
        assertEquals(new BigDecimal("250.50"), MoneyUtil.toMoney(250.5));
    }

    @Test
    public void toMoneyDropsSubCentPrecision() {
        assertEquals(new BigDecimal("10.12"), MoneyUtil.toMoney(10.129));
    }

    @Test
    public void normalizeSmallAmounts() {
        assertEquals(0.5, MoneyUtil.normalize(0.5), 0.0);
        assertEquals(12.5, MoneyUtil.normalize(12.5), 0.0);
    }

    @Test
    public void scaleHandlesNull() {
        assertEquals(new BigDecimal("0.00"), MoneyUtil.scale(null));
    }

    @Test
    public void scaleRoundsHalfUp() {
        assertEquals(new BigDecimal("1.01"), MoneyUtil.scale(new BigDecimal("1.005")));
    }

    @Test
    public void isPositive() {
        assertTrue(MoneyUtil.isPositive(new BigDecimal("0.01")));
        assertFalse(MoneyUtil.isPositive(BigDecimal.ZERO));
        assertFalse(MoneyUtil.isPositive(null));
    }

    @Test
    public void formatsCurrency() {
        assertEquals("$1,234.50", MoneyUtil.format(new BigDecimal("1234.5")));
        assertEquals("-$20.00", MoneyUtil.format(new BigDecimal("-20")));
        assertEquals("$0.00", MoneyUtil.format(null));
    }
}
