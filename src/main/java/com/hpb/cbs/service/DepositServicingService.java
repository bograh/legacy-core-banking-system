package com.hpb.cbs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.exception.BankingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;

/**
 * Early break of a term deposit goes through maker-checker since 4.10 (CBS-2497): the customer or
 * a teller asks, and a member of staff approves once the customer has confirmed the reduced interest.
 *
 * @author mthompson
 * @since 4.10
 */
@Service
public class DepositServicingService {

    @Autowired
    private TermDepositService termDepositService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private ObjectMapper objectMapper;

    public ApprovalRequest requestBreak(String depositNumber) {
        TermDeposit td = termDepositService.find(depositNumber);
        if (!TermDeposit.STATUS_ACTIVE.equals(td.getStatus())) {
            throw new BankingException("Term deposit " + depositNumber + " is not active");
        }
        if (pendingBreak(depositNumber) != null) {
            throw new BankingException("An early break of " + depositNumber + " is already awaiting approval");
        }
        Map<String, BigDecimal> quote = termDepositService.breakQuote(td);
        return approvalService.submit(ApprovalRequest.TYPE_TD_BREAK, td.getPayoutAccount().getAccountNumber(),
                td.getPrincipal(), Collections.singletonMap("depositNumber", depositNumber),
                "Break TD " + depositNumber + " early: pays " + quote.get("total") + " (interest "
                        + quote.get("interest") + " at " + quote.get("rate") + ")");
    }

    public ApprovalRequest pendingBreak(String depositNumber) {
        for (ApprovalRequest r : approvalService.pending()) {
            if (ApprovalRequest.TYPE_TD_BREAK.equals(r.getRequestType())
                    && depositNumber.equals(String.valueOf(read(r).get("depositNumber")))) {
                return r;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> read(ApprovalRequest r) {
        try {
            return objectMapper.readValue(r.getPayload(), Map.class);
        } catch (Exception e) {
            throw new BankingException("Corrupt approval payload " + r.getId(), e);
        }
    }
}
