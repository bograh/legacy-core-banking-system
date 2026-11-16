package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.BeneficiaryRequest;
import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import com.hpb.cbs.repository.BeneficiaryRepository;
import com.hpb.cbs.repository.ExternalPaymentRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.LedgerUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * Beneficiaries and outgoing external payments via the clearing house (simulated).
 *
 * @author salvarez
 * @since 4.5 (CBS-2010)
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    /** HPB's own routing number - payments to it must be internal transfers */
    public static final String HPB_ROUTING = "011000015";

    /** simulated clearing settles this long after a payment is sent */
    private static final long SETTLEMENT_DELAY_MS = 2 * 60 * 1000L;

    @Autowired
    private BeneficiaryRepository beneficiaryRepository;

    @Autowired
    private ExternalPaymentRepository paymentRepository;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private BusinessCalendar calendar;

    // ------------------------------------------------------------ beneficiaries

    @Transactional
    public Beneficiary addBeneficiary(Customer customer, BeneficiaryRequest req) {
        if (!isValidRoutingNumber(req.getBankCode())) {
            throw new BankingException("Invalid bank routing number");
        }
        if (HPB_ROUTING.equals(req.getBankCode())) {
            throw new BankingException("Use an internal transfer for HPB accounts");
        }
        if (StringUtils.isBlank(req.getAccountNumber()) || req.getAccountNumber().length() > 34) {
            throw new BankingException("Invalid beneficiary account number");
        }
        Beneficiary b = new Beneficiary();
        b.setCustomer(customer);
        b.setNickname(req.getNickname());
        b.setBankCode(req.getBankCode());
        b.setAccountNumber(req.getAccountNumber().trim());
        b.setAccountName(req.getAccountName());
        b.setCreatedAt(new Date());
        b = beneficiaryRepository.save(b);
        auditService.log("BENEFICIARY_ADDED", "CUSTOMER", customer.getId(), b.getBankCode() + "/" + b.getAccountNumber());
        return b;
    }

    @Transactional
    public void deleteBeneficiary(Beneficiary b) {
        beneficiaryRepository.delete(b);
        auditService.log("BENEFICIARY_DELETED", "CUSTOMER", b.getCustomer().getId(), String.valueOf(b.getId()));
    }

    public Beneficiary findBeneficiary(Long id) {
        return beneficiaryRepository.findById(id).orElseThrow(() -> new BankingException("Beneficiary not found"));
    }

    public List<Beneficiary> beneficiariesFor(String username) {
        return beneficiaryRepository.findByCustomerUsername(username);
    }

    /** ABA checksum: 3*(d1+d4+d7) + 7*(d2+d5+d8) + (d3+d6+d9) == 0 mod 10 */
    public static boolean isValidRoutingNumber(String rtn) {
        if (rtn == null || !rtn.matches("\\d{9}")) {
            return false;
        }
        int[] d = new int[9];
        for (int i = 0; i < 9; i++) {
            d[i] = rtn.charAt(i) - '0';
        }
        int sum = 3 * (d[0] + d[3] + d[6]) + 7 * (d[1] + d[4] + d[7]) + (d[2] + d[5] + d[8]);
        return sum % 10 == 0;
    }

    // ---------------------------------------------------------------- payments

    @Transactional
    public ExternalPayment sendExternal(ExternalPaymentRequest req, String initiatedBy) {
        if (req.getRequestId() != null) {
            ExternalPayment previous = paymentRepository.findFirstByRequestIdAndStatus(req.getRequestId(),
                    ExternalPayment.SETTLED);
            if (previous != null) {
                log.info("Duplicate request {} - returning payment {}", req.getRequestId(), previous.getPaymentRef());
                return previous;
            }
        }

        Account from = accountService.getActiveAccount(req.getFromAccount());
        Beneficiary b = findBeneficiary(req.getBeneficiaryId());
        if (!b.getCustomer().getId().equals(from.getCustomer().getId())) {
            throw new BankingException("Beneficiary does not belong to the account holder");
        }
        if (req.getAmount() == null || req.getAmount().signum() <= 0) {
            throw new BankingException("Payment amount must be positive");
        }
        BigDecimal amount = req.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = Constants.EXTERNAL_PAYMENT_FEE;
        if (accountService.getSpendingPower(from).compareTo(amount.add(fee)) < 0) {
            throw new InsufficientFundsException(from.getAccountNumber());
        }

        Date now = new Date();
        LocalDate valueDate = calendar.paymentValueDate(now);
        from.setBalance(from.getBalance().subtract(amount));
        accountDao.save(from);
        AccountTransaction out = LedgerUtil.newEntry(from, TransactionType.EXTERNAL_OUT, amount,
                "Payment to " + b.getAccountName() + " " + b.getBankCode() + "/" + b.getAccountNumber()
                        + (req.getReference() == null ? "" : " - " + req.getReference()), Constants.CHANNEL_API);
        out.setValueDate(valueDate);
        transactionDao.save(out);
        from.setBalance(from.getBalance().subtract(fee));
        accountDao.save(from);
        transactionDao.save(LedgerUtil.newEntry(from, TransactionType.FEE, fee, "External payment fee",
                Constants.CHANNEL_BATCH));

        ExternalPayment p = new ExternalPayment();
        p.setPaymentRef("EXP" + LedgerUtil.randomDigits(12));
        p.setRequestId(req.getRequestId());
        p.setFromAccount(from);
        p.setBankCode(b.getBankCode());
        p.setBeneficiaryAccount(b.getAccountNumber());
        p.setBeneficiaryName(b.getAccountName());
        p.setAmount(amount);
        p.setFee(fee);
        p.setReference(req.getReference());
        p.setStatus(ExternalPayment.PENDING);
        p.setCreatedBy(initiatedBy);
        p.setCreatedAt(now);
        p.setValueDate(valueDate);
        p = paymentRepository.save(p);
        auditService.log("EXTERNAL_PAYMENT", "ACCOUNT", from.getId(),
                p.getPaymentRef() + " " + amount + " to " + b.getBankCode() + "/" + b.getAccountNumber());
        return p;
    }

    /**
     * Clearing simulator: PENDING payments are sent once their value date is reached; SENT payments
     * settle after a short delay. Payments to account numbers ending in 000 are returned (simulates
     * "account closed"), and the operator rejects files whose settlement date is not a banking day.
     */
    @Transactional
    public int processClearing(Date now) {
        int changed = 0;
        LocalDate today = LocalDateTime.ofInstant(now.toInstant(), calendar.zone()).toLocalDate();
        for (ExternalPayment p : paymentRepository.findByStatus(ExternalPayment.PENDING)) {
            if (p.getValueDate() != null && p.getValueDate().isAfter(today)) {
                continue;
            }
            p.setStatus(ExternalPayment.SENT);
            p.setSentAt(now);
            changed++;
        }
        Date cutoff = new Date(now.getTime() - SETTLEMENT_DELAY_MS);
        for (ExternalPayment p : paymentRepository.findByStatusAndSentAtBefore(ExternalPayment.SENT, cutoff)) {
            String returnReason = null;
            if (p.getValueDate() != null && !calendar.isBusinessDay(p.getValueDate())) {
                returnReason = "Rejected by operator: settlement date " + p.getValueDate() + " is not a banking day";
            } else if (p.getBeneficiaryAccount().endsWith("000")) {
                returnReason = "R02 Account closed";
            }
            if (returnReason != null) {
                p.setStatus(ExternalPayment.RETURNED);
                p.setReturnReason(returnReason.length() > 100 ? returnReason.substring(0, 100) : returnReason);
                Account from = p.getFromAccount();
                from.setBalance(from.getBalance().add(p.getAmount()));
                accountDao.save(from);
                transactionDao.save(LedgerUtil.newEntry(from, TransactionType.EXTERNAL_RETURN, p.getAmount(),
                        "Returned payment " + p.getPaymentRef() + " (" + returnReason + ")", Constants.CHANNEL_BATCH));
            } else {
                p.setStatus(ExternalPayment.SETTLED);
            }
            p.setCompletedAt(now);
            changed++;
        }
        return changed;
    }

    public List<ExternalPayment> paymentsFor(String username) {
        return paymentRepository.findByFromAccountCustomerUsernameOrderByCreatedAtDesc(username);
    }

    public List<ExternalPayment> recentPayments() {
        return paymentRepository.findTop100ByOrderByCreatedAtDesc();
    }

    public ExternalPayment findPayment(String paymentRef) {
        ExternalPayment p = paymentRepository.findByPaymentRef(paymentRef);
        if (p == null) {
            throw new BankingException("Payment not found: " + paymentRef);
        }
        return p;
    }
}
