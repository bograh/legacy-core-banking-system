package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.exception.BankingException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dormant accounts (CBS-2502, CMP-2026-11). An active account with no customer-initiated activity
 * (branch or online) for the inactivity period becomes DORMANT: no payments in or out until a member
 * of staff has checked the customer's ID and a second one approves the reactivation.
 *
 * @author jokafor
 * @since 4.10
 */
@Service
public class DormancyService {

    private static final Logger log = LoggerFactory.getLogger(DormancyService.class);

    @Value("${cbs.dormancy.months:12}")
    private int inactivityMonths;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountServicingService servicingService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private BusinessCalendar calendar;

    @Transactional
    public int flagDormant() {
        LocalDate cutoff = calendar.today().minusMonths(inactivityMonths);
        List<Account> inactive = accountDao.findInactiveSince(java.sql.Date.valueOf(cutoff));
        for (Account a : inactive) {
            a.setStatus(Account.STATUS_DORMANT);
            accountDao.save(a);
            auditService.log("ACCOUNT_DORMANT", "ACCOUNT", a.getId(), a.getAccountNumber()
                    + " no customer activity since " + cutoff);
        }
        log.info("Dormancy: {} accounts flagged (no activity since {})", inactive.size(), cutoff);
        return inactive.size();
    }

    public ApprovalRequest requestReactivation(String accountNumber, String idChecked) {
        Account account = accountService.findAccount(accountNumber);
        if (!Account.STATUS_DORMANT.equals(account.getStatus())) {
            throw new BankingException("Account " + accountNumber + " is not dormant");
        }
        if (StringUtils.isBlank(idChecked)) {
            throw new BankingException("Record the ID document you saw");
        }
        for (ApprovalRequest r : servicingService.pendingFor(accountNumber)) {
            if (ApprovalRequest.TYPE_REACTIVATION.equals(r.getRequestType())) {
                throw new BankingException("Reactivation of " + accountNumber + " is already awaiting approval");
            }
        }
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("accountNumber", accountNumber);
        payload.put("idChecked", idChecked);
        return approvalService.submit(ApprovalRequest.TYPE_REACTIVATION, accountNumber, null, payload,
                "Reactivate dormant " + accountNumber + " (ID: " + idChecked + ")");
    }

    @Transactional
    public void reactivate(Map<String, Object> payload) {
        String accountNumber = (String) payload.get("accountNumber");
        Account account = accountService.findAccount(accountNumber);
        if (!Account.STATUS_DORMANT.equals(account.getStatus())) {
            throw new BankingException("Account " + accountNumber + " is no longer dormant (" + account.getStatus() + ")");
        }
        account.setStatus(Account.STATUS_ACTIVE);
        accountDao.save(account);
        auditService.log("ACCOUNT_REACTIVATED", "ACCOUNT", account.getId(), accountNumber + " ID " + payload.get("idChecked"));
    }

    public List<Account> dormantAccounts() {
        return accountDao.findByStatus(Account.STATUS_DORMANT);
    }
}
