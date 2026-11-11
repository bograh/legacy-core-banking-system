package com.hpb.cbs.service;

import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.StatementDTO;
import com.hpb.cbs.dto.StatementLineDTO;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.util.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * Downloadable statements (CBS-2494): a statement for whole banking days with an opening balance,
 * as CSV or as a printable page. Days run midnight to midnight bank time, the same as value dates
 * and cut-offs (CBS-2410).
 *
 * @author dlee
 * @since 4.10
 */
@Service
public class StatementExportService {

    /** longest period one download may cover */
    public static final int MAX_DAYS = 366;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private BusinessCalendar calendar;

    @Transactional(readOnly = true)
    public StatementDTO statement(Account account, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BankingException("Choose a start and end date");
        }
        if (from.plusDays(MAX_DAYS).isBefore(to)) {
            throw new BankingException("A statement can cover up to " + MAX_DAYS + " days");
        }
        ZoneId zone = calendar.zone();
        Date start = Date.from(from.atStartOfDay(zone).toInstant());
        Date end = Date.from(to.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1));

        StatementDTO stmt = new StatementDTO();
        stmt.setAccountNumber(account.getAccountNumber());
        stmt.setAccountType(account.getAccountType().name());
        stmt.setAccountHolder(account.getCustomer() == null ? "" : account.getCustomer().getFullName());
        stmt.setFromDate(DateUtil.fromLocalDate(from));
        stmt.setToDate(DateUtil.fromLocalDate(to));
        stmt.setGeneratedAt(new Date());

        BigDecimal opening = openingBalance(account, from);
        stmt.setOpeningBalance(opening);

        List<AccountTransaction> txns =
                transactionDao.findByAccountIdAndCreatedAtBetweenOrderByCreatedAtAsc(account.getId(), start, end);
        BigDecimal credits = BigDecimal.ZERO;
        BigDecimal debits = BigDecimal.ZERO;
        for (AccountTransaction t : txns) {
            StatementLineDTO line = new StatementLineDTO();
            line.setDate(t.getCreatedAt());
            line.setReference(t.getReference());
            line.setDescription(t.getDescription());
            line.setCounterparty(t.getCounterpartyAccountNumber());
            line.setBalance(t.getBalanceAfter());
            if (t.getTxnType().isCredit()) {
                line.setCredit(t.getAmount());
                credits = credits.add(t.getAmount());
            } else {
                line.setDebit(t.getAmount());
                debits = debits.add(t.getAmount());
            }
            stmt.getLines().add(line);
        }
        stmt.setTotalCredits(credits);
        stmt.setTotalDebits(debits);
        stmt.setTransactionCount(txns.size());
        stmt.setClosingBalance(txns.isEmpty() ? opening : txns.get(txns.size() - 1).getBalanceAfter());
        return stmt;
    }

    /** balance at the close of the day before the statement starts */
    private BigDecimal openingBalance(Account account, LocalDate from) {
        AccountTransaction last = transactionDao.findFirstByAccountIdAndCreatedAtBeforeOrderByCreatedAtDescIdDesc(
                account.getId(), DateUtil.fromLocalDate(from));
        return last == null ? BigDecimal.ZERO : last.getBalanceAfter();
    }

    public String toCsv(StatementDTO stmt) {
        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd");
        SimpleDateFormat time = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        time.setTimeZone(TimeZone.getTimeZone(calendar.zone()));
        StringBuilder sb = new StringBuilder();
        sb.append("Harbor Point Bank statement\r\n");
        sb.append("Account,").append(cell(stmt.getAccountNumber())).append(',').append(cell(stmt.getAccountType())).append("\r\n");
        sb.append("Account holder,").append(cell(stmt.getAccountHolder())).append("\r\n");
        sb.append("Period,").append(day.format(stmt.getFromDate())).append(',').append(day.format(stmt.getToDate())).append("\r\n");
        sb.append("Opening balance,").append(stmt.getOpeningBalance()).append("\r\n");
        sb.append("\r\nDate,Reference,Description,Counterparty,Debit,Credit,Balance\r\n");
        for (StatementLineDTO l : stmt.getLines()) {
            sb.append(time.format(l.getDate())).append(',')
                    .append(cell(l.getReference())).append(',')
                    .append(cell(l.getDescription())).append(',')
                    .append(cell(l.getCounterparty())).append(',')
                    .append(l.getDebit() == null ? "" : l.getDebit()).append(',')
                    .append(l.getCredit() == null ? "" : l.getCredit()).append(',')
                    .append(l.getBalance()).append("\r\n");
        }
        sb.append("\r\nTotal debits,").append(stmt.getTotalDebits()).append("\r\n");
        sb.append("Total credits,").append(stmt.getTotalCredits()).append("\r\n");
        sb.append("Closing balance,").append(stmt.getClosingBalance()).append("\r\n");
        return sb.toString();
    }

    /** quoted, and text that a spreadsheet would treat as a formula is prefixed with ' */
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
