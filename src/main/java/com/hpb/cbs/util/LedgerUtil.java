package com.hpb.cbs.util;

import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.utils.SecurityUtils;

import java.math.BigDecimal;
import java.util.Date;
import java.util.UUID;

/**
 * Builds ledger entries. Older services (TransactionService, TransferService) still have their own copies.
 */
public final class LedgerUtil {

    private LedgerUtil() {
    }

    /**
     * Call AFTER the account balance has been updated; balanceAfter is taken from the account.
     */
    public static AccountTransaction newEntry(Account account, TransactionType type, BigDecimal amount,
                                              String description, String channel) {
        AccountTransaction t = new AccountTransaction();
        t.setAccount(account);
        t.setTxnType(type);
        t.setAmount(amount);
        t.setBalanceAfter(account.getBalance());
        t.setDescription(description != null && description.length() > 140 ? description.substring(0, 140) : description);
        t.setReference(prefix(type) + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        t.setCreatedAt(new Date());
        t.setCreatedBy(SecurityUtils.currentUsername());
        t.setChannel(channel);
        return t;
    }

    private static String prefix(TransactionType type) {
        switch (type) {
            case LOAN_DISBURSEMENT:
            case LOAN_REPAYMENT:
                return "LN";
            case TD_OPEN:
            case TD_PAYOUT:
                return "TD";
            case CARD:
                return "CRD";
            case EXTERNAL_OUT:
            case EXTERNAL_RETURN:
                return "EXT";
            case REVERSAL_DEBIT:
            case REVERSAL_CREDIT:
                return "REV";
            default:
                return "TXN";
        }
    }

    public static String randomDigits(int n) {
        StringBuilder sb = new StringBuilder();
        java.util.Random r = new java.util.Random();
        for (int i = 0; i < n; i++) {
            sb.append(r.nextInt(10));
        }
        return sb.toString();
    }
}
