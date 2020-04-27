package com.hpb.cbs.dao;

import com.hpb.cbs.entity.LoanInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface LoanInstallmentDao extends JpaRepository<LoanInstallment, Long> {

    List<LoanInstallment> findByLoanIdOrderByInstallmentNoAsc(Long loanId);

    List<LoanInstallment> findByStatusAndDueDateBefore(String status, LocalDate date);
}
