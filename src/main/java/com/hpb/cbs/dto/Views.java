package com.hpb.cbs.dto;

import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.entity.CardTransaction;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanInstallment;
import com.hpb.cbs.entity.StandingOrder;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.util.DateUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON views for entities with lazy associations (Jackson can't serialise Hibernate proxies).
 * Quicker than a DTO class per entity.
 */
public final class Views {

    private Views() {
    }

    public static Map<String, Object> hold(AccountHold h) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", h.getId());
        m.put("accountNumber", h.getAccount().getAccountNumber());
        m.put("amount", h.getAmount());
        m.put("holdType", h.getHoldType());
        m.put("reason", h.getReason());
        m.put("status", h.getStatus());
        m.put("placedBy", h.getPlacedBy());
        m.put("placedAt", DateUtil.formatDateTime(h.getPlacedAt()));
        m.put("expiryDate", DateUtil.format(h.getExpiryDate()));
        m.put("releasedBy", h.getReleasedBy());
        return m;
    }

    public static Map<String, Object> loan(Loan l) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("loanNumber", l.getLoanNumber());
        m.put("product", l.getProduct().getCode());
        m.put("customerNumber", l.getCustomer().getCustomerNumber());
        m.put("borrower", l.getCustomer().getFullName());
        m.put("accountNumber", l.getAccount().getAccountNumber());
        m.put("principal", l.getPrincipal());
        m.put("annualRate", l.getAnnualRate());
        m.put("termMonths", l.getTermMonths());
        m.put("monthlyInstallment", l.getMonthlyInstallment());
        m.put("outstandingPrincipal", l.getOutstandingPrincipal());
        m.put("status", l.getStatus());
        m.put("purpose", l.getPurpose());
        m.put("appliedDate", DateUtil.format(l.getAppliedDate()));
        m.put("approvedBy", l.getApprovedBy());
        m.put("disbursedDate", l.getDisbursedDate());
        m.put("closedDate", l.getClosedDate());
        return m;
    }

    public static List<Map<String, Object>> schedule(List<LoanInstallment> list) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        for (LoanInstallment i : list) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("installmentNo", i.getInstallmentNo());
            m.put("dueDate", i.getDueDate());
            m.put("principalDue", i.getPrincipalDue());
            m.put("interestDue", i.getInterestDue());
            m.put("totalDue", i.getTotalDue());
            m.put("lateFee", i.getLateFee());
            m.put("paidAmount", i.getPaidAmount());
            m.put("status", i.getStatus());
            m.put("paidDate", i.getPaidDate());
            rows.add(m);
        }
        return rows;
    }

    public static Map<String, Object> termDeposit(TermDeposit td) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("depositNumber", td.getDepositNumber());
        m.put("customerNumber", td.getCustomer().getCustomerNumber());
        m.put("payoutAccount", td.getPayoutAccount().getAccountNumber());
        m.put("principal", td.getPrincipal());
        m.put("annualRate", td.getAnnualRate());
        m.put("termMonths", td.getTermMonths());
        m.put("startDate", DateUtil.format(td.getStartDate()));
        m.put("maturityDate", DateUtil.format(td.getMaturityDate()));
        m.put("autoRenew", td.getAutoRenew());
        m.put("status", td.getStatus());
        m.put("interestPaid", td.getInterestPaid());
        m.put("closedDate", DateUtil.format(td.getClosedDate()));
        return m;
    }

    public static Map<String, Object> card(Card c) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("cardNumber", c.getCardNumber());
        m.put("maskedNumber", c.getMaskedNumber());
        m.put("accountNumber", c.getAccount().getAccountNumber());
        m.put("cardholderName", c.getCardholderName());
        m.put("expiry", c.getExpiry());
        m.put("status", c.getStatus());
        m.put("blockReason", c.getBlockReason());
        m.put("dailyLimit", c.getDailyLimit());
        m.put("onlineEnabled", c.isOnlineEnabled());
        m.put("travelFrom", c.getTravelFrom());
        m.put("travelTo", c.getTravelTo());
        m.put("replacedBy", c.getReplacedBy() == null ? null : "**** " + c.getReplacedBy().substring(c.getReplacedBy().length() - 4));
        return m;
    }

    public static Map<String, Object> cardTxn(CardTransaction t) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("date", DateUtil.formatDateTime(t.getCreatedAt()));
        m.put("amount", t.getAmount());
        m.put("merchant", t.getMerchant());
        m.put("channel", t.getChannel());
        m.put("result", t.getResult());
        m.put("declineReason", t.getDeclineReason());
        m.put("ledgerReference", t.getLedgerReference());
        m.put("status", t.getStatus());
        m.put("authCode", t.getAuthCode());
        m.put("settledAmount", t.getSettledAmount());
        m.put("settledAt", DateUtil.formatDateTime(t.getSettledAt()));
        return m;
    }

    public static Map<String, Object> beneficiary(Beneficiary b) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", b.getId());
        m.put("nickname", b.getNickname());
        m.put("bankCode", b.getBankCode());
        m.put("accountNumber", b.getAccountNumber());
        m.put("accountName", b.getAccountName());
        m.put("activeFrom", DateUtil.formatDateTime(b.getActiveFrom()));
        m.put("coolingOff", b.isCoolingOff());
        return m;
    }

    public static Map<String, Object> payment(ExternalPayment p) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("paymentRef", p.getPaymentRef());
        m.put("requestId", p.getRequestId());
        m.put("fromAccount", p.getFromAccount().getAccountNumber());
        m.put("bankCode", p.getBankCode());
        m.put("beneficiaryAccount", p.getBeneficiaryAccount());
        m.put("beneficiaryName", p.getBeneficiaryName());
        m.put("amount", p.getAmount());
        m.put("fee", p.getFee());
        m.put("reference", p.getReference());
        m.put("status", p.getStatus());
        m.put("returnReason", p.getReturnReason());
        m.put("createdAt", DateUtil.formatDateTime(p.getCreatedAt()));
        return m;
    }

    public static Map<String, Object> standingOrder(StandingOrder so) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", so.getId());
        m.put("fromAccount", so.getFromAccount().getAccountNumber());
        m.put("toAccount", so.getToAccountNumber());
        m.put("beneficiaryId", so.getBeneficiary() == null ? null : so.getBeneficiary().getId());
        m.put("amount", so.getAmount());
        m.put("dayOfMonth", so.getDayOfMonth());
        m.put("nextRunDate", so.getNextRunDate());
        m.put("endDate", so.getEndDate());
        m.put("lastRunDate", so.getLastRunDate());
        m.put("failureCount", so.getFailureCount());
        m.put("status", so.getStatus());
        m.put("reference", so.getReference());
        return m;
    }
}
