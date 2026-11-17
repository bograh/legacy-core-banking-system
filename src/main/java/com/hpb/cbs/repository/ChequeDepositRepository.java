package com.hpb.cbs.repository;

import com.hpb.cbs.entity.ChequeDeposit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChequeDepositRepository extends JpaRepository<ChequeDeposit, Long> {

    ChequeDeposit findByChequeRef(String chequeRef);

    List<ChequeDeposit> findByStatusIn(List<String> statuses);

    List<ChequeDeposit> findTop100ByOrderByDepositedAtDesc();

    List<ChequeDeposit> findByAccountIdOrderByDepositedAtDesc(Long accountId);
}
