package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.AccountType;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.AccountNotFoundException;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.UUID;

/**
 * Internal (on-us) transfers between HPB accounts.
 *
 * @author mthompson
 * @since 2.0 (2017)
 */
@Service
@Transactional
public class TransferService {

    private static final Logger LOGGER = Logger.getLogger(TransferService.class);

    private static final BigDecimal LARGE_TRANSFER_THRESHOLD = new BigDecimal("10000");

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AuditService auditService;

    @Autowired
    private NotificationService notificationService;

    /**
     * @return the reference shared by both legs of the transfer
     */
    public synchronized String transfer(TransferRequest request) {
        if (request.getFromAccount() == null || request.getToAccount() == null) {
            throw new BankingException("Both accounts are required");
        }
        if (request.getFromAccount().equals(request.getToAccount())) {
            throw new BankingException("Cannot transfer to the same account");
        }
        if (request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new BankingException("Transfer amount must be positive");
        }

        Account from = accountDao.findByAccountNumber(request.getFromAccount());
        if (from == null) {
            throw new AccountNotFoundException(request.getFromAccount());
        }
        Account to = accountDao.findByAccountNumber(request.getToAccount());
        if (to == null) {
            throw new AccountNotFoundException(request.getToAccount());
        }
        if (!from.isActive() || !to.isActive()) {
            throw new BankingException("Both accounts must be active");
        }

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        BigDecimal available = from.getBalance();
        if (from.getAccountType() == AccountType.CURRENT && from.getOverdraftLimit() != null) {
            available = available.add(from.getOverdraftLimit());
        }
        if (available.compareTo(amount) < 0) {
            throw new InsufficientFundsException(from.getAccountNumber());
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        accountDao.save(from);
        accountDao.save(to);

        String ref = "TRF" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        Date now = new Date();
        String remarks = request.getRemarks() == null ? "" : " - " + request.getRemarks();

        transactionDao.save(newEntry(from, TransactionType.TRANSFER_OUT, amount, ref, now,
                "Transfer to " + to.getAccountNumber() + remarks, to.getAccountNumber()));
        transactionDao.save(newEntry(to, TransactionType.TRANSFER_IN, amount, ref, now,
                "Transfer from " + from.getAccountNumber() + remarks, from.getAccountNumber()));

        auditService.log("TRANSFER", "ACCOUNT", from.getId(),
                "Transfer " + amount + " " + from.getAccountNumber() + " -> " + to.getAccountNumber() + " ref " + ref);

        if (amount.compareTo(LARGE_TRANSFER_THRESHOLD) >= 0) {
            notificationService.notifyLargeTransfer(from.getAccountNumber(), amount);
        }
        LOGGER.info("Transfer " + ref + " completed: " + amount);
        return ref;
    }

    private AccountTransaction newEntry(Account account, TransactionType type, BigDecimal amount, String ref,
                                        Date when, String description, String counterparty) {
        AccountTransaction t = new AccountTransaction();
        t.setAccount(account);
        t.setTxnType(type);
        t.setAmount(amount);
        t.setBalanceAfter(account.getBalance());
        t.setReference(ref);
        t.setCreatedAt(when);
        t.setDescription(description.length() > 140 ? description.substring(0, 140) : description);
        t.setCounterpartyAccountNumber(counterparty);
        t.setCreatedBy(SecurityUtils.currentUsername());
        t.setChannel(Constants.CHANNEL_API);
        return t;
    }
}
