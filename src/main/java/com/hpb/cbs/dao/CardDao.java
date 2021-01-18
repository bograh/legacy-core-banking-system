package com.hpb.cbs.dao;

import com.hpb.cbs.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CardDao extends JpaRepository<Card, Long> {

    Card findByCardNumber(String cardNumber);

    List<Card> findByAccountCustomerUsername(String username);

    List<Card> findByAccountId(Long accountId);
}
