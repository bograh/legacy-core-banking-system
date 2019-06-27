package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.StatementDTO;
import com.hpb.cbs.dto.StatementLineDTO;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.exception.AccountNotFoundException;
import com.hpb.cbs.util.DateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * Account statements. PDF rendering (iText) was removed in 3.0; statements are JSON / HTML only.
 *
 * @author dlee
 */
@Service
public class StatementService {

    private static final Logger log = LoggerFactory.getLogger(StatementService.class);

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Transactional
    public StatementDTO generateStatement(String accountNumber, Date from, Date to) {
        long start = System.currentTimeMillis();
        Account account = accountDao.findByAccountNumber(accountNumber);
        if (account == null) {
            throw new AccountNotFoundException(accountNumber);
        }
        if (to == null) {
            to = new Date();
        }
        if (from == null) {
            from = DateUtil.daysAgo(30);
        }

        StatementDTO stmt = new StatementDTO();
        stmt.setAccountNumber(account.getAccountNumber());
        stmt.setAccountType(account.getAccountType().name());
        stmt.setAccountHolder(account.getCustomer() != null ? account.getCustomer().getFullName() : "");
        stmt.setFromDate(from);
        stmt.setToDate(to);
        stmt.setGeneratedAt(new Date());

        List<AccountTransaction> txns =
                transactionDao.findByAccountIdAndCreatedAtBetweenOrderByCreatedAtAsc(account.getId(), from, to);

        BigDecimal credits = BigDecimal.ZERO;
        BigDecimal debits = BigDecimal.ZERO;
        for (AccountTransaction t : txns) {
            StatementLineDTO line = new StatementLineDTO();
            line.setDate(t.getCreatedAt());
            line.setReference(t.getReference());
            line.setDescription(t.getDescription());
            line.setBalance(t.getBalanceAfter());
            if (t.getTxnType().isCredit()) {
                line.setCredit(t.getAmount());
                credits = credits.add(t.getAmount());
            } else {
                line.setDebit(t.getAmount());
                debits = debits.add(t.getAmount());
            }
            if (t.getCounterpartyAccountNumber() != null) {
                Account other = accountDao.findByAccountNumber(t.getCounterpartyAccountNumber());
                if (other != null && other.getCustomer() != null) {
                    line.setCounterparty(other.getAccountNumber() + " " + other.getCustomer().getFullName());
                } else {
                    line.setCounterparty(t.getCounterpartyAccountNumber());
                }
            }
            stmt.getLines().add(line);
        }

        stmt.setTotalCredits(credits);
        stmt.setTotalDebits(debits);
        stmt.setTransactionCount(txns.size());
        stmt.setClosingBalance(txns.isEmpty() ? account.getBalance() : txns.get(txns.size() - 1).getBalanceAfter());

        log.debug("Statement for {} generated in {} ms", accountNumber, System.currentTimeMillis() - start);
        return stmt;
    }
}
