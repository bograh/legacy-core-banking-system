package com.hpb.cbs.service;

import com.hpb.cbs.dao.CardTransactionDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.CardTransaction;
import com.hpb.cbs.entity.ReconBreak;
import com.hpb.cbs.entity.ReconRun;
import com.hpb.cbs.entity.TellerTill;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.ReconBreakRepository;
import com.hpb.cbs.repository.ReconRunRepository;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Daily reconciliation (CBS-2430). Replaces the checks Finance ran by hand each morning:
 * <ul>
 *   <li>LEDGER_BALANCE - every account's book balance equals the sum of its ledger entries</li>
 *   <li>GL_MOVEMENT - the day's customer ledger movement equals the GL 2000 movement</li>
 *   <li>UNPOSTED - nothing from earlier days is still waiting to be journalled</li>
 *   <li>CARD_AUTH_AGED - no card authorisation is still holding funds past its expiry (CBS-2421)</li>
 *   <li>TILL - tills closed with a variance, and tills never closed (CBS-2398)</li>
 * </ul>
 * Each check writes its differences as breaks. Re-running a date replaces that date's OPEN breaks;
 * resolved breaks are kept.
 *
 * @author salvarez
 * @since 4.8.0 (CBS-2430)
 */
@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    /** stop listing account breaks after this many; the summary still counts them */
    private static final int MAX_BREAKS_PER_CHECK = 500;

    /*
     * Native for speed: the ledger is 1.4M rows in production and JPQL can't push the sign
     * logic into the GROUP BY. Credit types as per TransactionType.
     */
    private static final String LEDGER_BALANCE_SQL =
            "SELECT a.ACCOUNT_NUMBER, a.BALANCE, COALESCE(SUM(CASE WHEN t.TXN_TYPE IN "
            + "('DEPOSIT', 'TRANSFER_IN', 'INTEREST', 'TD_PAYOUT', 'LOAN_DISBURSEMENT', 'EXTERNAL_RETURN', 'CHEQUE_DEPOSIT') "
            + "THEN t.AMOUNT ELSE -t.AMOUNT END), 0) AS LEDGER "
            + "FROM ACCOUNT a LEFT JOIN ACCT_TXN t ON t.ACCOUNT_ID = a.ID "
            + "GROUP BY a.ID, a.ACCOUNT_NUMBER, a.BALANCE "
            + "HAVING a.BALANCE <> COALESCE(SUM(CASE WHEN t.TXN_TYPE IN "
            + "('DEPOSIT', 'TRANSFER_IN', 'INTEREST', 'TD_PAYOUT', 'LOAN_DISBURSEMENT', 'EXTERNAL_RETURN', 'CHEQUE_DEPOSIT') "
            + "THEN t.AMOUNT ELSE -t.AMOUNT END), 0) "
            + "ORDER BY a.ACCOUNT_NUMBER";

    @PersistenceContext
    private EntityManager em;

    @Autowired
    private ReconRunRepository runRepository;

    @Autowired
    private ReconBreakRepository breakRepository;

    @Autowired
    private GeneralLedgerService generalLedgerService;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AuditService auditService;

    @Autowired
    private CardTransactionDao cardTransactionDao;

    @Autowired
    private TillService tillService;

    @Value("${cbs.cards.auth-hold-days:7}")
    private int authHoldDays;

    @Transactional
    public ReconRun run(LocalDate businessDate) {
        ReconRun run = new ReconRun();
        run.setBusinessDate(businessDate);
        run.setStartedAt(LocalDateTime.now());
        run.setRunBy(SecurityUtils.currentUsername());
        run = runRepository.save(run);

        breakRepository.deleteOpenForDate(businessDate);
        List<ReconBreak> breaks = new ArrayList<ReconBreak>();
        int checks = 0;

        checks++;
        breaks.addAll(ledgerBalances(businessDate));
        checks++;
        breaks.addAll(glMovement(businessDate));
        checks++;
        breaks.addAll(unposted(businessDate));
        checks++;
        breaks.addAll(agedCardAuthorisations(businessDate));
        checks++;
        breaks.addAll(tills(businessDate));

        for (ReconBreak b : breaks) {
            b.setRunId(run.getId());
        }
        breakRepository.saveAll(breaks);

        run.setChecksRun(checks);
        run.setBreaksFound(breaks.size());
        run.setStatus("COMPLETED");
        run.setCompletedAt(LocalDateTime.now());
        auditService.log("RECON_RUN", "RECON", run.getId(), businessDate + ": " + breaks.size() + " breaks");
        log.info("Reconciliation {} complete: {} checks, {} breaks", businessDate, checks, breaks.size());
        return runRepository.save(run);
    }

    @SuppressWarnings("unchecked")
    List<ReconBreak> ledgerBalances(LocalDate businessDate) {
        List<Object[]> rows = em.createNativeQuery(LEDGER_BALANCE_SQL).getResultList();
        List<ReconBreak> breaks = new ArrayList<ReconBreak>();
        for (Object[] r : rows) {
            if (breaks.size() >= MAX_BREAKS_PER_CHECK) {
                log.warn("Ledger balance check: more than {} breaks, list truncated ({} in total)",
                        MAX_BREAKS_PER_CHECK, rows.size());
                break;
            }
            BigDecimal balance = (BigDecimal) r[1];
            BigDecimal ledger = (BigDecimal) r[2];
            breaks.add(new ReconBreak(businessDate, ReconBreak.LEDGER_BALANCE, (String) r[0], ledger, balance,
                    "Book balance " + balance + ", ledger entries sum to " + ledger));
        }
        return breaks;
    }

    List<ReconBreak> glMovement(LocalDate businessDate) {
        Map<String, Object> r = generalLedgerService.depositsReconciliation(businessDate);
        BigDecimal ledger = (BigDecimal) r.get("ledgerNetMovement");
        BigDecimal gl = (BigDecimal) r.get("glNetMovement");
        List<ReconBreak> breaks = new ArrayList<ReconBreak>();
        if (ledger.compareTo(gl) != 0) {
            breaks.add(new ReconBreak(businessDate, ReconBreak.GL_MOVEMENT, GeneralLedgerService.GL_CUSTOMER_DEPOSITS,
                    ledger, gl, r.get("ledgerTransactions") + " ledger entries; GL 2000 movement differs"));
        }
        return breaks;
    }

    List<ReconBreak> unposted(LocalDate businessDate) {
        long n = transactionDao.countByGlPostedAtIsNullAndCreatedAtBefore(DateUtil.fromLocalDate(businessDate));
        List<ReconBreak> breaks = new ArrayList<ReconBreak>();
        if (n > 0) {
            breaks.add(new ReconBreak(businessDate, ReconBreak.UNPOSTED, "ACCT_TXN", BigDecimal.ZERO,
                    BigDecimal.valueOf(n), n + " ledger entries from before " + businessDate + " not yet journalled"));
        }
        return breaks;
    }

    List<ReconBreak> agedCardAuthorisations(LocalDate businessDate) {
        Date cutoff = DateUtil.fromLocalDate(businessDate.minusDays(authHoldDays + 1));
        long n = cardTransactionDao.countByStatusAndCreatedAtBefore(CardTransaction.AUTHORISED, cutoff);
        List<ReconBreak> breaks = new ArrayList<ReconBreak>();
        if (n > 0) {
            breaks.add(new ReconBreak(businessDate, ReconBreak.CARD_AUTH_AGED, "CARD_TXN", BigDecimal.ZERO,
                    BigDecimal.valueOf(n), n + " card authorisations older than " + authHoldDays
                    + " days still AUTHORISED (expiry job not run?)"));
        }
        return breaks;
    }

    List<ReconBreak> tills(LocalDate businessDate) {
        List<ReconBreak> breaks = new ArrayList<ReconBreak>();
        for (TellerTill t : tillService.tillsFor(businessDate)) {
            if (TellerTill.CLOSED.equals(t.getStatus()) && t.getVariance() != null && t.getVariance().signum() != 0) {
                breaks.add(new ReconBreak(businessDate, ReconBreak.TILL, t.getTillCode(), t.getExpectedCash(),
                        t.getDeclaredCash(), t.getTellerUsername() + " closed " + t.getTillCode()
                        + (t.getVariance().signum() < 0 ? " short" : " over")));
            }
        }
        for (TellerTill t : tillService.leftOpenBefore(businessDate)) {
            breaks.add(new ReconBreak(businessDate, ReconBreak.TILL, t.getTillCode(), null, null,
                    t.getTellerUsername() + " never closed " + t.getTillCode() + " for " + t.getBusinessDate()));
        }
        return breaks;
    }

    @Transactional
    public ReconBreak resolve(Long id, String note) {
        if (StringUtils.isBlank(note)) {
            throw new BankingException("A resolution note is required");
        }
        ReconBreak b = breakRepository.findById(id).orElseThrow(() -> new BankingException("Break not found: " + id));
        if (!ReconBreak.OPEN.equals(b.getStatus())) {
            throw new BankingException("Break " + id + " is already " + b.getStatus());
        }
        b.setStatus(ReconBreak.RESOLVED);
        b.setResolvedBy(SecurityUtils.currentUsername());
        b.setResolvedAt(LocalDateTime.now());
        b.setResolutionNote(note.length() > 200 ? note.substring(0, 200) : note);
        auditService.log("RECON_BREAK_RESOLVED", "RECON", id, b.getCheckType() + " " + b.getItemRef() + ": " + note);
        return breakRepository.save(b);
    }

    public List<ReconRun> recentRuns() {
        return runRepository.findTop30ByOrderByStartedAtDesc();
    }

    public List<ReconBreak> openBreaks() {
        return breakRepository.findTop200ByStatusOrderByBusinessDateDescIdAsc(ReconBreak.OPEN);
    }

    public long openBreakCount() {
        return breakRepository.countByStatus(ReconBreak.OPEN);
    }

    public List<ReconBreak> breaksFor(LocalDate date) {
        return breakRepository.findByBusinessDateOrderByCheckTypeAscIdAsc(date);
    }
}
