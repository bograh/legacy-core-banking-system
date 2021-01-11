package com.hpb.cbs.entity;

public enum TransactionType {
    DEPOSIT(true),
    WITHDRAWAL(false),
    TRANSFER_IN(true),
    TRANSFER_OUT(false),
    INTEREST(true),
    FEE(false),
    TD_OPEN(false),
    TD_PAYOUT(true),
    LOAN_DISBURSEMENT(true),
    LOAN_REPAYMENT(false),
    CARD(false);

    private final boolean credit;

    TransactionType(boolean credit) {
        this.credit = credit;
    }

    public boolean isCredit() {
        return credit;
    }
}
