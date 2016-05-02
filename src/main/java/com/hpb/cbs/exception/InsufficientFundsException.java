package com.hpb.cbs.exception;

public class InsufficientFundsException extends BankingException {

    private static final long serialVersionUID = 1L;

    public InsufficientFundsException(String accountNumber) {
        super("Insufficient funds in account " + accountNumber);
    }
}
