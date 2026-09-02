package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.TransactionDTO;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.AccountType;
import com.hpb.cbs.entity.TillMovement;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.MoneyUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Teller cash operations: deposits, withdrawals and the associated fees.
 *
 * @author rkumar
 * @author dlee
 */
@Service
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AmlService amlService;

    @Autowired
    private BusinessCalendar calendar;

    @Autowired
    private TillService tillService;

    @Transactional
    public AccountTransaction deposit(TransactionRequest request) {
        if (request.getAmount() <= 0) {
            throw new BankingException("Deposit amount must be positive");
        }
        Account account = accountService.getActiveAccount(request.getAccountNumber());
        BigDecimal amount = MoneyUtil.toMoney(request.getAmount());

        account.setBalance(account.getBalance().add(amount));
        accountDao.save(account);

        AccountTransaction txn = newTransaction(account, TransactionType.DEPOSIT, amount,
                describe("Cash deposit", request.getRemarks()), request.getChannel());
        transactionDao.save(txn);
        if (Constants.CHANNEL_BRANCH.equals(txn.getChannel())) {
            tillService.recordCash(TillMovement.CASH_IN, amount, txn.getReference());
        }

        auditService.log("DEPOSIT", "ACCOUNT", account.getId(),
                "Deposit of " + amount + " to " + account.getAccountNumber() + " ref " + txn.getReference());
        amlService.screenCashDeposit(account, txn);
        log.info("Deposit {} to {} new balance {}", amount, account.getAccountNumber(), account.getBalance());
        return txn;
    }

    public AccountTransaction withdraw(TransactionRequest request) {
        if (request.getAmount() <= 0) {
            throw new BankingException("Withdrawal amount must be positive");
        }
        if (StringUtils.isBlank(request.getAccountNumber())) {
            throw new BankingException("Account number is required");
        }
        return processWithdrawal(request);
    }

    @Transactional
    public AccountTransaction processWithdrawal(TransactionRequest request) {
        Account account = accountService.getActiveAccount(request.getAccountNumber());
        BigDecimal amount = MoneyUtil.toMoney(request.getAmount());

        if (amount.compareTo(Constants.MAX_SINGLE_WITHDRAWAL) > 0) {
            throw new BankingException("Withdrawal exceeds single transaction limit");
        }

        BigDecimal newBalance = account.getBalance().subtract(amount);
        BigDecimal newAvailable = newBalance.subtract(accountService.getHeldAmount(account));
        if (account.getAccountType() == AccountType.SAVINGS && newAvailable.signum() < 0) {
            throw new InsufficientFundsException(account.getAccountNumber());
        }
        BigDecimal floor = account.getOverdraftLimit() == null
                ? BigDecimal.ZERO : account.getOverdraftLimit().negate();
        if (newAvailable.compareTo(floor) < 0) {
            throw new InsufficientFundsException(account.getAccountNumber());
        }

        account.setBalance(newBalance);
        accountDao.save(account);

        AccountTransaction txn = newTransaction(account, TransactionType.WITHDRAWAL, amount,
                describe("Cash withdrawal", request.getRemarks()), request.getChannel());
        transactionDao.save(txn);
        if (Constants.CHANNEL_BRANCH.equals(txn.getChannel())) {
            tillService.recordCash(TillMovement.CASH_OUT, amount, txn.getReference());
        }

        if (newBalance.signum() < 0) {
            applyOverdraftFee(account);
        } else if (newBalance.compareTo(new BigDecimal("50")) < 0) {
            notificationService.notifyLowBalance(account.getAccountNumber(), newBalance);
        }

        auditService.log("WITHDRAWAL", "ACCOUNT", account.getId(),
                "Withdrawal of " + amount + " from " + account.getAccountNumber() + " ref " + txn.getReference());
        amlService.screenCashWithdrawal(account, txn);
        return txn;
    }

    private void applyOverdraftFee(Account account) {
        BigDecimal fee = Constants.OVERDRAFT_FEE;
        // BigDecimal fee = account.getBalance().abs().multiply(new BigDecimal("0.05"));  // pre-2017 pricing
        account.setBalance(account.getBalance().subtract(fee));
        accountDao.save(account);

        AccountTransaction feeTxn = newTransaction(account, TransactionType.FEE, fee,
                "Overdraft fee", Constants.CHANNEL_BATCH);
        transactionDao.save(feeTxn);
        notificationService.notifyOverdraft(account.getAccountNumber(), fee);
        log.info("Overdraft fee {} applied to {}", fee, account.getAccountNumber());
    }

    public List<TransactionDTO> getHistory(String accountNumber, int page, int size) {
        Account account = accountService.findAccount(accountNumber);
        if (size <= 0 || size > 500) {
            size = 50;
        }
        List<TransactionDTO> result = new ArrayList<TransactionDTO>();
        for (AccountTransaction t : transactionDao.findByAccountId(account.getId(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")))) {
            result.add(TransactionDTO.from(t));
        }
        return result;
    }

    // TODO: consolidate with TransferService#newEntry
    private AccountTransaction newTransaction(Account account, TransactionType type, BigDecimal amount,
                                              String description, String channel) {
        AccountTransaction txn = new AccountTransaction();
        txn.setAccount(account);
        txn.setTxnType(type);
        txn.setAmount(amount);
        txn.setBalanceAfter(account.getBalance());
        txn.setDescription(description);
        txn.setReference("TXN" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        txn.setCreatedAt(new Date());
        txn.setCreatedBy(SecurityUtils.currentUsername());
        txn.setChannel(channel == null ? Constants.CHANNEL_BRANCH : channel);
        txn.setValueDate(calendar.branchValueDate(txn.getCreatedAt()));
        return txn;
    }

    private String describe(String base, String remarks) {
        if (StringUtils.isBlank(remarks)) {
            return base;
        }
        return base + " - " + remarks.trim();
    }
}
