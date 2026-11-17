package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.FeeArrears;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.FeeArrearsRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.LedgerUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * Fees an account could not pay (CBS-2502). Monthly fees used to be taken regardless and pushed
 * accounts without an overdraft into an unarranged negative balance; now the part that cannot be
 * paid is recorded here and collected from later credits, oldest first.
 *
 * @author jokafor
 * @since 4.10
 */
@Service
public class FeeArrearsService {

    private static final Logger log = LoggerFactory.getLogger(FeeArrearsService.class);

    @Autowired
    private FeeArrearsRepository arrearsRepository;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    /**
     * Takes what the account can pay of the fee and records the rest as arrears.
     *
     * @return the amount charged now
     */
    @Transactional
    public BigDecimal charge(Account account, BigDecimal fee, String description) {
        BigDecimal payable = accountService.getSpendingPower(account).max(BigDecimal.ZERO).min(fee);
        if (payable.signum() > 0) {
            account.setBalance(account.getBalance().subtract(payable));
            accountDao.save(account);
            transactionDao.save(LedgerUtil.newEntry(account, TransactionType.FEE, payable, description,
                    Constants.CHANNEL_BATCH));
        }
        BigDecimal unpaid = fee.subtract(payable);
        if (unpaid.signum() > 0) {
            FeeArrears a = new FeeArrears();
            a.setAccount(account);
            a.setAmount(unpaid);
            a.setDescription(description.length() > 100 ? description.substring(0, 100) : description);
            a.setCreatedAt(new Date());
            arrearsRepository.save(a);
            auditService.log("FEE_ARREARS", "ACCOUNT", account.getId(), description + " unpaid " + unpaid);
        }
        return payable;
    }

    /**
     * Collects outstanding arrears from the available balance (not the overdraft) of active accounts.
     *
     * @return number of arrears records that received a payment
     */
    @Transactional
    public int collect() {
        int touched = 0;
        for (FeeArrears a : arrearsRepository.findByStatusOrderByCreatedAtAsc(FeeArrears.OUTSTANDING)) {
            Account account = a.getAccount();
            if (!account.isActive()) {
                continue;
            }
            BigDecimal pay = accountService.getAvailableBalance(account).max(BigDecimal.ZERO).min(a.getRemaining());
            if (pay.signum() <= 0) {
                continue;
            }
            account.setBalance(account.getBalance().subtract(pay));
            accountDao.save(account);
            transactionDao.save(LedgerUtil.newEntry(account, TransactionType.FEE, pay,
                    "Arrears: " + a.getDescription(), Constants.CHANNEL_BATCH));
            a.setCollected(a.getCollected().add(pay));
            if (a.getRemaining().signum() <= 0) {
                a.setStatus(FeeArrears.COLLECTED);
                a.setSettledAt(new Date());
            }
            arrearsRepository.save(a);
            touched++;
        }
        if (touched > 0) {
            log.info("Fee arrears: collected on {} records", touched);
        }
        return touched;
    }

    @Transactional
    public FeeArrears waive(Long id, String reason) {
        FeeArrears a = arrearsRepository.findById(id).orElseThrow(() -> new BankingException("Arrears not found: " + id));
        if (!FeeArrears.OUTSTANDING.equals(a.getStatus())) {
            throw new BankingException("Arrears " + id + " is already " + a.getStatus());
        }
        a.setStatus(FeeArrears.WAIVED);
        a.setWaivedBy(SecurityUtils.currentUsername());
        a.setSettledAt(new Date());
        auditService.log("FEE_ARREARS_WAIVED", "ACCOUNT", a.getAccount().getId(),
                a.getDescription() + " " + a.getRemaining() + " waived: " + reason);
        return arrearsRepository.save(a);
    }

    public List<FeeArrears> forAccount(Account account) {
        return arrearsRepository.findByAccountIdOrderByCreatedAtDesc(account.getId());
    }

    public List<FeeArrears> outstanding() {
        return arrearsRepository.findByStatusOrderByCreatedAtAsc(FeeArrears.OUTSTANDING);
    }
}
