package com.hpb.cbs.dao;

import com.hpb.cbs.entity.AccountHold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface AccountHoldDao extends JpaRepository<AccountHold, Long> {

    List<AccountHold> findByAccountIdOrderByPlacedAtDesc(Long accountId);

    @Query("select coalesce(sum(h.amount), 0) from AccountHold h where h.account.id = :accountId "
            + "and h.status = 'ACTIVE' and (h.expiryDate is null or h.expiryDate >= CURRENT_DATE)")
    BigDecimal sumActiveHolds(@Param("accountId") Long accountId);
}
