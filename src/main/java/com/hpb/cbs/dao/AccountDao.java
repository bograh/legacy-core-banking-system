package com.hpb.cbs.dao;

import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Repository
public interface AccountDao extends JpaRepository<Account, Long> {

    /** returns null when not found (pre-Optional API, lots of callers depend on this) */
    Account findByAccountNumber(String accountNumber);

    List<Account> findByCustomerId(Long customerId);

    List<Account> findByCustomerUsername(String username);

    List<Account> findByAccountTypeAndStatus(AccountType accountType, String status);

    List<Account> findByStatus(String status);

    /** active accounts opened before the cut-off with no customer-initiated entry since (CBS-2502) */
    @Query("select a from Account a where a.status = 'ACTIVE' and a.openedDate < :cutoff and not exists "
            + "(select t.id from AccountTransaction t where t.account = a and t.createdAt >= :cutoff "
            + "and t.channel in ('BRANCH', 'API'))")
    List<Account> findInactiveSince(@Param("cutoff") Date cutoff);

    boolean existsByAccountNumber(String accountNumber);

    @Modifying
    @Query("update Account a set a.balance = a.balance + :amount, a.lastInterestDate = :postedAt where a.id = :id")
    int creditInterest(@Param("id") Long id, @Param("amount") BigDecimal amount, @Param("postedAt") Date postedAt);

    // @Query(value = "SELECT * FROM ACCOUNT WHERE BALANCE < 0", nativeQuery = true)
    // List<Account> findOverdrawn();
}
