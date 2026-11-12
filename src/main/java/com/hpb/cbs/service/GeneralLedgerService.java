package com.hpb.cbs.service;

import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.GlAccount;
import com.hpb.cbs.entity.GlEntry;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.repository.GlAccountRepository;
import com.hpb.cbs.repository.GlEntryRepository;
import com.hpb.cbs.util.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Posting rules from customer ledger (ACCT_TXN) to the general ledger, plus trial balance and
 * the daily deposits reconciliation that replaced Finance's spreadsheet.
 *
 * @author salvarez
 * @since 4.5.4 (CBS-2077)
 */
@Service
public class GeneralLedgerService {

    public static final String GL_CASH = "1000";
    public static final String GL_CLEARING = "1100";
    public static final String GL_LOANS = "1200";
    public static final String GL_CUSTOMER_DEPOSITS = "2000";
    public static final String GL_TERM_DEPOSITS = "2100";
    public static final String GL_TRANSFER_SUSPENSE = "2900";
    public static final String GL_FEE_INCOME = "4100";
    public static final String GL_INTEREST_EXPENSE = "5000";
    public static final String GL_CASH_DIFFERENCES = "5900";

    /** type -> {debit GL, credit GL} */
    private static final Map<TransactionType, String[]> RULES = new EnumMap<TransactionType, String[]>(TransactionType.class);

    static {
        RULES.put(TransactionType.DEPOSIT, new String[]{GL_CASH, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.WITHDRAWAL, new String[]{GL_CUSTOMER_DEPOSITS, GL_CASH});
        RULES.put(TransactionType.TRANSFER_OUT, new String[]{GL_CUSTOMER_DEPOSITS, GL_TRANSFER_SUSPENSE});
        RULES.put(TransactionType.TRANSFER_IN, new String[]{GL_TRANSFER_SUSPENSE, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.INTEREST, new String[]{GL_INTEREST_EXPENSE, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.FEE, new String[]{GL_CUSTOMER_DEPOSITS, GL_FEE_INCOME});
        RULES.put(TransactionType.TD_OPEN, new String[]{GL_CUSTOMER_DEPOSITS, GL_TERM_DEPOSITS});
        RULES.put(TransactionType.TD_PAYOUT, new String[]{GL_TERM_DEPOSITS, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.LOAN_DISBURSEMENT, new String[]{GL_LOANS, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.LOAN_REPAYMENT, new String[]{GL_CUSTOMER_DEPOSITS, GL_LOANS});
        RULES.put(TransactionType.CARD, new String[]{GL_CUSTOMER_DEPOSITS, GL_CLEARING});
        RULES.put(TransactionType.EXTERNAL_OUT, new String[]{GL_CUSTOMER_DEPOSITS, GL_CLEARING});
        RULES.put(TransactionType.EXTERNAL_RETURN, new String[]{GL_CLEARING, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.CHEQUE_DEPOSIT, new String[]{GL_CLEARING, GL_CUSTOMER_DEPOSITS});
        RULES.put(TransactionType.CHEQUE_RETURN, new String[]{GL_CUSTOMER_DEPOSITS, GL_CLEARING});
    }

    @Autowired
    private GlEntryRepository glEntryRepository;

    @Autowired
    private GlAccountRepository glAccountRepository;

    @Autowired
    private TransactionDao transactionDao;

    public List<GlEntry> post(AccountTransaction t, LocalDate journalDate) {
        String[] rule = ruleFor(t);
        if (rule == null) {
            throw new IllegalStateException("No GL posting rule for " + t.getTxnType());
        }
        String narrative = t.getTxnType() + " " + t.getReference();
        GlEntry dr = new GlEntry(journalDate, rule[0], t.getAmount(), BigDecimal.ZERO, t.getId(), narrative);
        GlEntry cr = new GlEntry(journalDate, rule[1], BigDecimal.ZERO, t.getAmount(), t.getId(), narrative);
        return glEntryRepository.saveAll(Arrays.asList(dr, cr));
    }

    /** a reversal posts the original entry's rule the other way round (CBS-2415) */
    private String[] ruleFor(AccountTransaction t) {
        if (t.getReversalOfId() == null) {
            return RULES.get(t.getTxnType());
        }
        AccountTransaction original = transactionDao.findById(t.getReversalOfId()).orElse(null);
        String[] rule = original == null ? null : RULES.get(original.getTxnType());
        return rule == null ? null : new String[]{rule[1], rule[0]};
    }

    /**
     * Till over/short at close (CBS-2398). Not a customer entry, so it is journalled directly.
     * Shortage: Dr 5900 / Cr 1000. Overage: Dr 1000 / Cr 5900.
     */
    public List<GlEntry> postTillVariance(LocalDate journalDate, BigDecimal variance, String tillCode) {
        BigDecimal amt = variance.abs();
        String narrative = "Till " + tillCode + (variance.signum() < 0 ? " short " : " over ") + amt;
        String dr = variance.signum() < 0 ? GL_CASH_DIFFERENCES : GL_CASH;
        String cr = variance.signum() < 0 ? GL_CASH : GL_CASH_DIFFERENCES;
        return glEntryRepository.saveAll(Arrays.asList(
                new GlEntry(journalDate, dr, amt, BigDecimal.ZERO, null, narrative),
                new GlEntry(journalDate, cr, BigDecimal.ZERO, amt, null, narrative)));
    }

    public Map<String, Object> trialBalance(LocalDate asOf) {
        Map<String, String> names = new HashMap<String, String>();
        for (GlAccount a : glAccountRepository.findAll()) {
            names.put(a.getCode(), a.getName());
        }
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        BigDecimal totalDr = BigDecimal.ZERO;
        BigDecimal totalCr = BigDecimal.ZERO;
        for (Object[] r : glEntryRepository.trialBalance(asOf)) {
            BigDecimal dr = (BigDecimal) r[1];
            BigDecimal cr = (BigDecimal) r[2];
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("glCode", r[0]);
            row.put("name", names.get(r[0]));
            row.put("debit", dr);
            row.put("credit", cr);
            row.put("net", dr.subtract(cr));
            rows.add(row);
            totalDr = totalDr.add(dr);
            totalCr = totalCr.add(cr);
        }
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("asOf", asOf.toString());
        result.put("accounts", rows);
        result.put("totalDebits", totalDr);
        result.put("totalCredits", totalCr);
        result.put("balanced", totalDr.compareTo(totalCr) == 0);
        return result;
    }

    /**
     * Compares the net movement on customer accounts for a day (from ACCT_TXN) with the movement on
     * the customer deposits control account (GL 2000) journalled for that day.
     */
    public Map<String, Object> depositsReconciliation(LocalDate date) {
        List<AccountTransaction> txns = transactionDao.findByCreatedAtBetween(
                DateUtil.fromLocalDate(date), DateUtil.fromLocalDate(date.plusDays(1)));
        BigDecimal ledgerNet = BigDecimal.ZERO;
        for (AccountTransaction t : txns) {
            ledgerNet = t.getTxnType().isCredit() ? ledgerNet.add(t.getAmount()) : ledgerNet.subtract(t.getAmount());
        }
        BigDecimal glNet = BigDecimal.ZERO;
        for (Object[] r : glEntryRepository.movementsForDate(date)) {
            if (GL_CUSTOMER_DEPOSITS.equals(r[0])) {
                glNet = ((BigDecimal) r[2]).subtract((BigDecimal) r[1]);
            }
        }
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("date", date.toString());
        result.put("ledgerTransactions", txns.size());
        result.put("ledgerNetMovement", ledgerNet);
        result.put("glNetMovement", glNet);
        result.put("difference", ledgerNet.subtract(glNet));
        result.put("unpostedTransactions", transactionDao.countByGlPostedAtIsNullAndCreatedAtBefore(
                DateUtil.fromLocalDate(date.plusDays(1))));
        return result;
    }
}
