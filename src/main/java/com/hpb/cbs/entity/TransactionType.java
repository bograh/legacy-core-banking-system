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
    CARD(false),
    EXTERNAL_OUT(false),
    EXTERNAL_RETURN(true),
    /** contra entries posted by a reversal (CBS-2415) */
    REVERSAL_DEBIT(false),
    REVERSAL_CREDIT(true),
    /** cheques paid in at a branch and cheques returned unpaid (CBS-2506) */
    CHEQUE_DEPOSIT(true),
    CHEQUE_RETURN(false);

    private final boolean credit;

    TransactionType(boolean credit) {
        this.credit = credit;
    }

    public boolean isCredit() {
        return credit;
    }
}
