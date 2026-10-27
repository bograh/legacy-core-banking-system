package com.hpb.cbs.dao;

import com.hpb.cbs.entity.TermDeposit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;

@Repository
public interface TermDepositDao extends JpaRepository<TermDeposit, Long> {

    TermDeposit findByDepositNumber(String depositNumber);

    List<TermDeposit> findByCustomerUsername(String username);

    List<TermDeposit> findByCustomerId(Long customerId);

    List<TermDeposit> findByStatusAndMaturityDate(String status, Date maturityDate);
}
