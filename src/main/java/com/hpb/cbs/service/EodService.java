package com.hpb.cbs.service;

import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.EodRun;
import com.hpb.cbs.entity.GlEntry;
import com.hpb.cbs.repository.EodRunRepository;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * End of day: journals every ledger entry not yet posted to the GL (up to the end of the business
 * date) and records the run. Also picks up anything missed on previous days.
 *
 * @author salvarez
 * @since 4.5.4 (CBS-2077)
 */
@Service
public class EodService {

    private static final Logger log = LoggerFactory.getLogger(EodService.class);

    private static final int BATCH_SIZE = 500;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private GeneralLedgerService generalLedgerService;

    @Autowired
    private EodRunRepository eodRunRepository;

    @Autowired
    private AuditService auditService;

    @Transactional
    public EodRun runEndOfDay(LocalDate businessDate) {
        EodRun run = new EodRun();
        run.setBusinessDate(businessDate);
        run.setStartedAt(LocalDateTime.now());
        run.setRunBy(SecurityUtils.currentUsername());

        Date cutoff = DateUtil.fromLocalDate(businessDate.plusDays(1));
        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        int posted = 0;
        int page = 0;
        Page<AccountTransaction> batch;
        do {
            batch = transactionDao.findByGlPostedAtIsNullAndCreatedAtBefore(cutoff,
                    PageRequest.of(page, BATCH_SIZE, Sort.by("id")));
            Date now = new Date();
            for (AccountTransaction t : batch.getContent()) {
                for (GlEntry e : generalLedgerService.post(t, businessDate)) {
                    debits = debits.add(e.getDebit());
                    credits = credits.add(e.getCredit());
                }
                t.setGlPostedAt(now);
                posted++;
            }
            transactionDao.saveAll(batch.getContent());
            transactionDao.flush();
            log.debug("EOD {} batch {}: {} entries", businessDate, page, batch.getNumberOfElements());
            page++;
        } while (batch.hasNext());

        run.setTransactionsPosted(posted);
        run.setTotalDebits(debits);
        run.setTotalCredits(credits);
        run.setCompletedAt(LocalDateTime.now());
        eodRunRepository.save(run);
        auditService.log("EOD_RUN", "EOD", run.getId(), businessDate + ": " + posted + " transactions posted");
        log.info("EOD {} complete: {} transactions posted, Dr {} Cr {}", businessDate, posted, debits, credits);
        return run;
    }

    public List<EodRun> recentRuns() {
        return eodRunRepository.findTop30ByOrderByStartedAtDesc();
    }
}
