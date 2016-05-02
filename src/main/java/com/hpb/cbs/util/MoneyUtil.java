package com.hpb.cbs.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

/**
 * Money helpers.
 *
 * @author rkumar
 * @since 1.0
 */
public final class MoneyUtil {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private MoneyUtil() {
    }

    /**
     * Converts an amount captured by the teller UI / API into a ledger amount.
     */
    public static BigDecimal toMoney(double amount) {
        return BigDecimal.valueOf(normalize(amount)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Normalizes an amount to two decimal places (cents).
     */
    public static double normalize(double amount) {
        return ((long) (amount * 100)) / 100.0;
    }

    public static BigDecimal scale(BigDecimal amount) {
        if (amount == null) {
            return ZERO;
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean isPositive(BigDecimal amount) {
        return amount != null && amount.compareTo(BigDecimal.ZERO) > 0;
    }

    public static String format(BigDecimal amount) {
        if (amount == null) {
            return "$0.00";
        }
        DecimalFormat df = new DecimalFormat("$#,##0.00;-$#,##0.00");
        return df.format(amount);
    }
}
