package com.hpb.cbs.dao;

import com.hpb.cbs.entity.CardTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Repository
public interface CardTransactionDao extends JpaRepository<CardTransaction, Long> {

    List<CardTransaction> findTop50ByCardIdOrderByCreatedAtDesc(Long cardId);

    CardTransaction findFirstByAuthCodeAndStatusOrderByCreatedAtAsc(String authCode, String status);

    List<CardTransaction> findByStatusAndCreatedAtBefore(String status, Date before);

    long countByStatusAndCreatedAtBefore(String status, Date before);

    List<CardTransaction> findTop1000ByIdGreaterThanAndResultOrderByIdAsc(Long id, String result);

    CardTransaction findTopByOrderByIdDesc();

    @Query("select coalesce(sum(t.amount), 0) from CardTransaction t where t.card.id = :cardId "
            + "and t.result = 'APPROVED' and t.createdAt >= :since")
    BigDecimal sumApprovedSince(@Param("cardId") Long cardId, @Param("since") Date since);
}
