package com.hpb.cbs.dao;

import com.hpb.cbs.entity.AccountTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Repository
public interface TransactionDao extends JpaRepository<AccountTransaction, Long> {

    List<AccountTransaction> findByAccountIdOrderByCreatedAtDesc(Long accountId);

    List<AccountTransaction> findTop20ByAccountIdOrderByCreatedAtDesc(Long accountId);

    Page<AccountTransaction> findByAccountId(Long accountId, Pageable pageable);

    List<AccountTransaction> findByAccountIdAndCreatedAtBetweenOrderByCreatedAtAsc(Long accountId, Date from, Date to);

    AccountTransaction findFirstByAccountIdAndCreatedAtBeforeOrderByCreatedAtDescIdDesc(Long accountId, Date before);

    List<AccountTransaction> findTop1000ByIdGreaterThanOrderByIdAsc(Long id);

    AccountTransaction findTopByOrderByIdDesc();

    Page<AccountTransaction> findByGlPostedAtIsNullAndCreatedAtBefore(Date cutoff, Pageable pageable);

    long countByGlPostedAtIsNullAndCreatedAtBefore(Date cutoff);

    List<AccountTransaction> findByCreatedAtBetween(Date from, Date to);

    List<AccountTransaction> findByReferenceOrderByIdAsc(String reference);

    long countByAccountIdAndCreatedAtBetweenAndChannelIn(Long accountId, Date from, Date to, List<String> channels);

    @Query("select coalesce(sum(t.amount), 0) from AccountTransaction t where t.account.id = :accountId "
            + "and t.txnType = com.hpb.cbs.entity.TransactionType.DEPOSIT and t.channel = 'BRANCH' and t.createdAt >= :since")
    BigDecimal sumCashDepositsSince(@Param("accountId") Long accountId, @Param("since") Date since);

    @Query("select count(t) from AccountTransaction t where t.account.id = :accountId "
            + "and t.txnType = com.hpb.cbs.entity.TransactionType.DEPOSIT and t.channel = 'BRANCH' and t.createdAt >= :since")
    long countCashDepositsSince(@Param("accountId") Long accountId, @Param("since") Date since);

    @Query("select coalesce(sum(t.amount), 0) from AccountTransaction t where t.account.id = :accountId and t.txnType = com.hpb.cbs.entity.TransactionType.FEE and t.createdAt >= :since")
    BigDecimal sumFeesSince(@Param("accountId") Long accountId, @Param("since") Date since);
}
