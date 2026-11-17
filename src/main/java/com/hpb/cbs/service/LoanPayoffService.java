package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.LoanDao;
import com.hpb.cbs.dao.LoanInstallmentDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanInstallment;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.LedgerUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Early payoff of an instalment loan (CBS-2497): a quote for a settlement date, and paying the loan
 * off in full from a current or savings account.
 *
 * Quote = instalments already due and unpaid + principal not yet due + interest on that principal
 * since the last instalment date + early repayment fee.
 *
 * @author mthompson
 * @since 4.10
 */
@Service
public class LoanPayoffService {

    @Autowired
    private LoanService loanService;

    @Autowired
    private LoanDao loanDao;

    @Autowired
    private LoanInstallmentDao installmentDao;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    public Map<String, Object> quote(Loan loan, LocalDate settlementDate) {
        if (!Loan.STATUS_ACTIVE.equals(loan.getStatus())) {
            throw new BankingException("Loan " + loan.getLoanNumber() + " is not active");
        }
        if (settlementDate.isBefore(LocalDate.now())) {
            throw new BankingException("Settlement date cannot be in the past");
        }
        BigDecimal arrears = BigDecimal.ZERO;
        BigDecimal futurePrincipal = BigDecimal.ZERO;
        int futureInstalments = 0;
        LocalDate lastDue = loan.getDisbursedDate();
        for (LoanInstallment inst : installmentDao.findByLoanIdOrderByInstallmentNoAsc(loan.getId())) {
            boolean due = !inst.getDueDate().isAfter(settlementDate);
            if (due && inst.getDueDate().isAfter(lastDue)) {
                lastDue = inst.getDueDate();
            }
            if (LoanInstallment.PAID.equals(inst.getStatus())) {
                continue;
            }
            if (due) {
                arrears = arrears.add(inst.getAmountOutstanding());
            } else {
                BigDecimal paid = inst.getPaidAmount() == null ? BigDecimal.ZERO : inst.getPaidAmount();
                futurePrincipal = futurePrincipal.add(inst.getPrincipalDue().subtract(paid).max(BigDecimal.ZERO));
                futureInstalments++;
            }
        }
        long days = ChronoUnit.DAYS.between(lastDue, settlementDate) + 1;
        BigDecimal interest = futurePrincipal.multiply(loan.getAnnualRate()).multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(Constants.DAYS_IN_YEAR), 2, RoundingMode.HALF_UP);
        BigDecimal fee = futureInstalments > Constants.LOAN_EARLY_REPAYMENT_FEE_FREE_MONTHS
                ? futurePrincipal.multiply(Constants.LOAN_EARLY_REPAYMENT_FEE_RATE).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Map<String, Object> q = new LinkedHashMap<String, Object>();
        q.put("loanNumber", loan.getLoanNumber());
        q.put("settlementDate", settlementDate);
        q.put("arrears", arrears);
        q.put("principal", futurePrincipal);
        q.put("interestFrom", lastDue);
        q.put("interestDays", days);
        q.put("interest", interest);
        q.put("earlyRepaymentFee", fee);
        q.put("total", arrears.add(futurePrincipal).add(interest).add(fee));
        return q;
    }

    /**
     * Pays the loan off today. Instalments not yet due are settled at their principal; the interest
     * charged is the accrued interest in the quote.
     */
    @Transactional
    public Map<String, Object> payOff(String loanNumber, String fromAccountNumber) {
        Loan loan = loanService.findLoan(loanNumber);
        LocalDate today = LocalDate.now();
        Map<String, Object> q = quote(loan, today);
        BigDecimal total = (BigDecimal) q.get("total");
        Account from = fromAccountNumber == null ? loan.getAccount() : accountService.getActiveAccount(fromAccountNumber);
        if (!from.isActive()) {
            throw new BankingException("Account " + from.getAccountNumber() + " is not active");
        }
        if (accountService.getSpendingPower(from).compareTo(total) < 0) {
            throw new InsufficientFundsException(from.getAccountNumber());
        }
        from.setBalance(from.getBalance().subtract(total));
        accountDao.save(from);
        transactionDao.save(LedgerUtil.newEntry(from, TransactionType.LOAN_REPAYMENT, total,
                "Loan payoff " + loan.getLoanNumber(), Constants.CHANNEL_API));

        List<LoanInstallment> insts = installmentDao.findByLoanIdOrderByInstallmentNoAsc(loan.getId());
        for (LoanInstallment inst : insts) {
            if (LoanInstallment.PAID.equals(inst.getStatus())) {
                continue;
            }
            if (inst.getDueDate().isAfter(today)) {
                inst.setInterestDue(BigDecimal.ZERO);
                inst.setTotalDue(inst.getPrincipalDue());
            }
            BigDecimal late = inst.getLateFee() == null ? BigDecimal.ZERO : inst.getLateFee();
            inst.setPaidAmount(inst.getTotalDue().add(late));
            inst.setStatus(LoanInstallment.PAID);
            inst.setPaidDate(today);
            installmentDao.save(inst);
        }
        loan.setOutstandingPrincipal(BigDecimal.ZERO);
        loan.setStatus(Loan.STATUS_CLOSED);
        loan.setClosedDate(today);
        loanDao.save(loan);
        auditService.log("LOAN_PAID_OFF", "LOAN", loan.getId(), loan.getLoanNumber() + " paid off " + total
                + " from " + from.getAccountNumber() + " (interest " + q.get("interest") + ", fee "
                + q.get("earlyRepaymentFee") + ")");
        return q;
    }

    /** monthly instalment, total repayable and total interest for an application, before applying */
    public static Map<String, Object> preview(BigDecimal amount, BigDecimal annualRate, int months) {
        BigDecimal emi = LoanService.calculateInstallment(amount, annualRate, months);
        BigDecimal total = emi.multiply(BigDecimal.valueOf(months));
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("amount", amount.setScale(2, RoundingMode.HALF_UP));
        m.put("months", months);
        m.put("annualRate", annualRate);
        m.put("monthlyInstallment", emi);
        m.put("totalRepayable", total);
        m.put("totalInterest", total.subtract(amount).setScale(2, RoundingMode.HALF_UP));
        return m;
    }
}
