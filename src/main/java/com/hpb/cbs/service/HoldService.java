package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.util.MoneyUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * Holds / liens on deposit accounts (garnishee orders from the courts, manual branch holds).
 *
 * @author rkumar
 * @since 2.1 (CBS-530)
 */
@Service
public class HoldService {

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    @Transactional
    public AccountHold placeHold(String accountNumber, BigDecimal amount, String holdType, String reason, Date expiry) {
        Account account = accountService.findAccount(accountNumber);
        if (!MoneyUtil.isPositive(amount)) {
            throw new BankingException("Hold amount must be positive");
        }
        if (holdType == null) {
            holdType = AccountHold.TYPE_MANUAL;
        }
        if (!AccountHold.TYPE_LEGAL.equals(holdType) && !AccountHold.TYPE_MANUAL.equals(holdType)) {
            throw new BankingException("Unknown hold type " + holdType);
        }
        AccountHold hold = new AccountHold();
        hold.setAccount(account);
        hold.setAmount(MoneyUtil.scale(amount));
        hold.setHoldType(holdType);
        hold.setReason(reason);
        hold.setExpiryDate(expiry);
        hold.setPlacedBy(SecurityUtils.currentUsername());
        hold.setPlacedAt(new Date());
        hold = accountHoldDao.save(hold);
        auditService.log("HOLD_PLACED", "ACCOUNT", account.getId(),
                holdType + " hold " + hold.getAmount() + " on " + accountNumber + ": " + reason);
        return hold;
    }

    @Transactional
    public AccountHold release(Long holdId) {
        AccountHold hold = accountHoldDao.findById(holdId)
                .orElseThrow(() -> new BankingException("Hold not found: " + holdId));
        if (!"ACTIVE".equals(hold.getStatus())) {
            throw new BankingException("Hold is not active");
        }
        hold.setStatus("RELEASED");
        hold.setReleasedBy(SecurityUtils.currentUsername());
        hold.setReleasedAt(new Date());
        auditService.log("HOLD_RELEASED", "ACCOUNT", hold.getAccount().getId(), "Hold " + holdId + " released");
        return accountHoldDao.save(hold);
    }

    public List<AccountHold> holdsFor(String accountNumber) {
        Account account = accountService.findAccount(accountNumber);
        return accountHoldDao.findByAccountIdOrderByPlacedAtDesc(account.getId());
    }
}
