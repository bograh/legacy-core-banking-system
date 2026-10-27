package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.LoanDao;
import com.hpb.cbs.dao.LoanInstallmentDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.LoanApplicationRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanInstallment;
import com.hpb.cbs.entity.LoanProduct;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import com.hpb.cbs.repository.LoanProductRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.LedgerUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Instalment loans: application, disbursement, amortisation schedule and repayments.
 *
 * @author mthompson
 * @since 4.1 (CBS-1755)
 */
@Service
public class LoanService {

    private static final Logger log = LoggerFactory.getLogger(LoanService.class);

    private static final MathContext MC = MathContext.DECIMAL64;
    private static final BigDecimal TWELVE = new BigDecimal("12");

    @Autowired
    private LoanDao loanDao;

    @Autowired
    private LoanInstallmentDao installmentDao;

    @Autowired
    private LoanProductRepository productRepository;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    @Transactional
    public Loan apply(LoanApplicationRequest req) {
        Account account = accountService.getActiveAccount(req.getAccountNumber());
        Customer customer = account.getCustomer();
        if (!"VERIFIED".equals(customer.getKycStatus())) {
            throw new BankingException("Customer KYC not verified");
        }
        LoanProduct product = productRepository.findByCode(req.getProductCode());
        if (product == null || !product.isActive()) {
            throw new BankingException("Unknown loan product: " + req.getProductCode());
        }
        if (req.getAmount() == null || req.getAmount().signum() <= 0
                || req.getAmount().compareTo(product.getMaxAmount()) > 0) {
            throw new BankingException("Amount must be between 0 and " + product.getMaxAmount());
        }
        if (req.getTermMonths() < 3 || req.getTermMonths() > product.getMaxTermMonths()) {
            throw new BankingException("Term must be between 3 and " + product.getMaxTermMonths() + " months");
        }

        Loan loan = new Loan();
        loan.setLoanNumber("LN" + LedgerUtil.randomDigits(8));
        loan.setCustomer(customer);
        loan.setProduct(product);
        loan.setAccount(account);
        loan.setPrincipal(req.getAmount().setScale(2, RoundingMode.HALF_UP));
        loan.setAnnualRate(product.getAnnualRate());
        loan.setTermMonths(req.getTermMonths());
        loan.setMonthlyInstallment(calculateInstallment(loan.getPrincipal(), loan.getAnnualRate(), loan.getTermMonths()));
        loan.setOutstandingPrincipal(loan.getPrincipal());
        loan.setPurpose(req.getPurpose());
        loan.setStatus(Loan.STATUS_APPLIED);
        loan.setAppliedDate(new Date());
        loan = loanDao.save(loan);
        auditService.log("LOAN_APPLIED", "LOAN", loan.getId(),
                loan.getLoanNumber() + " " + product.getCode() + " " + loan.getPrincipal() + " x " + loan.getTermMonths());
        return loan;
    }

    /**
     * Called from ApprovalService once a checker has approved the application.
     */
    @Transactional
    public Loan approveAndDisburse(String loanNumber, String approver) {
        Loan loan = findLoan(loanNumber);
        if (!Loan.STATUS_APPLIED.equals(loan.getStatus())) {
            throw new BankingException("Loan " + loanNumber + " is not awaiting approval");
        }
        Account account = loan.getAccount();
        if (!account.isActive()) {
            throw new BankingException("Disbursement account is not active");
        }
        loan.setApprovedBy(approver);
        account.setBalance(account.getBalance().add(loan.getPrincipal()));
        accountDao.save(account);
        transactionDao.save(LedgerUtil.newEntry(account, TransactionType.LOAN_DISBURSEMENT, loan.getPrincipal(),
                "Loan disbursement " + loan.getLoanNumber(), Constants.CHANNEL_BATCH));

        loan.setDisbursedDate(LocalDate.now());
        loan.setStatus(Loan.STATUS_ACTIVE);
        loan.setInstallments(generateSchedule(loan));
        loanDao.save(loan);
        auditService.log("LOAN_DISBURSED", "LOAN", loan.getId(), loan.getLoanNumber() + " approved by " + approver);
        log.info("Loan {} disbursed: {} to {}", loanNumber, loan.getPrincipal(), account.getAccountNumber());
        return loan;
    }

    @Transactional
    public Loan reject(String loanNumber, String reason) {
        Loan loan = findLoan(loanNumber);
        loan.setStatus(Loan.STATUS_REJECTED);
        auditService.log("LOAN_REJECTED", "LOAN", loan.getId(), reason);
        return loanDao.save(loan);
    }

    /**
     * Standard annuity formula: P * r * (1+r)^n / ((1+r)^n - 1)
     */
    public static BigDecimal calculateInstallment(BigDecimal principal, BigDecimal annualRate, int months) {
        if (annualRate == null || annualRate.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        }
        BigDecimal r = annualRate.divide(TWELVE, MC);
        BigDecimal factor = BigDecimal.ONE.add(r).pow(months, MC);
        BigDecimal emi = principal.multiply(r, MC).multiply(factor, MC).divide(factor.subtract(BigDecimal.ONE), MC);
        return emi.setScale(2, RoundingMode.HALF_UP);
    }

    private List<LoanInstallment> generateSchedule(Loan loan) {
        BigDecimal r = loan.getAnnualRate().divide(TWELVE, MC);
        BigDecimal balance = loan.getPrincipal();
        BigDecimal emi = loan.getMonthlyInstallment();
        LocalDate firstDue = loan.getDisbursedDate().plusMonths(1);

        List<LoanInstallment> schedule = new ArrayList<LoanInstallment>();
        for (int i = 1; i <= loan.getTermMonths(); i++) {
            BigDecimal interest = balance.multiply(r).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalPart = emi.subtract(interest);
            balance = balance.subtract(principalPart);

            LoanInstallment inst = new LoanInstallment();
            inst.setLoan(loan);
            inst.setInstallmentNo(i);
            inst.setDueDate(firstDue.plusMonths(i - 1));
            inst.setInterestDue(interest);
            inst.setPrincipalDue(principalPart);
            inst.setTotalDue(emi);
            schedule.add(installmentDao.save(inst));
        }
        return schedule;
    }

    @Transactional
    public Loan repay(String loanNumber, BigDecimal amount, String fromAccountNumber) {
        Loan loan = findLoan(loanNumber);
        if (!Loan.STATUS_ACTIVE.equals(loan.getStatus())) {
            throw new BankingException("Loan " + loanNumber + " is not active");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new BankingException("Repayment amount must be positive");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);

        Account from = fromAccountNumber == null ? loan.getAccount() : accountService.getActiveAccount(fromAccountNumber);

        List<LoanInstallment> open = new ArrayList<LoanInstallment>();
        BigDecimal totalDue = BigDecimal.ZERO;
        for (LoanInstallment inst : installmentDao.findByLoanIdOrderByInstallmentNoAsc(loan.getId())) {
            if (!LoanInstallment.PAID.equals(inst.getStatus())) {
                open.add(inst);
                totalDue = totalDue.add(inst.getAmountOutstanding());
            }
        }
        if (amount.compareTo(totalDue) > 0) {
            throw new BankingException("Repayment exceeds amount due (" + totalDue + ")");
        }
        if (accountService.getSpendingPower(from).compareTo(amount) < 0) {
            throw new InsufficientFundsException(from.getAccountNumber());
        }

        from.setBalance(from.getBalance().subtract(amount));
        accountDao.save(from);
        transactionDao.save(LedgerUtil.newEntry(from, TransactionType.LOAN_REPAYMENT, amount,
                "Loan repayment " + loan.getLoanNumber(), Constants.CHANNEL_API));

        BigDecimal remaining = amount;
        LocalDate today = LocalDate.now();
        for (LoanInstallment inst : open) {
            if (remaining.signum() <= 0) {
                break;
            }
            BigDecimal pay = remaining.min(inst.getAmountOutstanding());
            inst.setPaidAmount(inst.getPaidAmount().add(pay));
            remaining = remaining.subtract(pay);
            if (inst.getAmountOutstanding().signum() <= 0) {
                inst.setStatus(LoanInstallment.PAID);
                inst.setPaidDate(today);
                loan.setOutstandingPrincipal(loan.getOutstandingPrincipal().subtract(inst.getPrincipalDue()));
            }
            installmentDao.save(inst);
        }

        if (loan.getOutstandingPrincipal().compareTo(BigDecimal.ZERO) == 0) {
            loan.setStatus(Loan.STATUS_CLOSED);
            loan.setClosedDate(today);
            auditService.log("LOAN_CLOSED", "LOAN", loan.getId(), loan.getLoanNumber());
        }
        auditService.log("LOAN_REPAYMENT", "LOAN", loan.getId(), loan.getLoanNumber() + " repaid " + amount);
        return loanDao.save(loan);
    }

    /**
     * Daily: flag missed instalments and charge the product late fee once.
     */
    @Transactional
    public int processArrears(LocalDate today) {
        int count = 0;
        for (LoanInstallment inst : installmentDao.findByStatusAndDueDateBefore(LoanInstallment.PENDING, today)) {
            inst.setStatus(LoanInstallment.OVERDUE);
            BigDecimal fee = inst.getLoan().getProduct().getLateFee();
            if (fee != null && (inst.getLateFee() == null || inst.getLateFee().signum() == 0)) {
                inst.setLateFee(fee);
            }
            installmentDao.save(inst);
            count++;
        }
        if (count > 0) {
            log.info("Arrears processing: {} instalments now overdue", count);
        }
        return count;
    }

    public Loan findLoan(String loanNumber) {
        Loan loan = loanDao.findByLoanNumber(loanNumber);
        if (loan == null) {
            throw new BankingException("Loan not found: " + loanNumber);
        }
        return loan;
    }

    public List<LoanInstallment> schedule(Loan loan) {
        return installmentDao.findByLoanIdOrderByInstallmentNoAsc(loan.getId());
    }

    public List<Loan> loansForUser(String username) {
        return loanDao.findByCustomerUsername(username);
    }

    public List<Loan> loansForCustomer(Long customerId) {
        return loanDao.findByCustomerId(customerId);
    }

    public List<Loan> allLoans() {
        return loanDao.findAll();
    }

    public List<LoanProduct> products() {
        return productRepository.findByActiveTrue();
    }
}
