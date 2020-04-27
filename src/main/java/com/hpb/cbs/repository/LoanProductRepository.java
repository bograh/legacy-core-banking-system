package com.hpb.cbs.repository;

import com.hpb.cbs.entity.LoanProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoanProductRepository extends JpaRepository<LoanProduct, Long> {

    LoanProduct findByCode(String code);

    List<LoanProduct> findByActiveTrue();
}
