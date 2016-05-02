package com.hpb.cbs.dao;

import com.hpb.cbs.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerDao extends JpaRepository<Customer, Long> {

    Customer findByUsername(String username);

    Customer findByCustomerNumber(String customerNumber);
}
