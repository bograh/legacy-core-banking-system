package com.hpb.cbs.controller;

import com.hpb.cbs.dto.CardAuthRequest;
import com.hpb.cbs.dto.CardAuthResponse;
import com.hpb.cbs.dto.CardSettlementRecord;
import com.hpb.cbs.service.CardService;
import com.hpb.cbs.service.CardSettlementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Endpoints called by the card network simulator (role NETWORK): authorisation and clearing.
 */
@RestController
@RequestMapping("/api/network")
public class NetworkController {

    @Autowired
    private CardService cardService;

    @Autowired
    private CardSettlementService cardSettlementService;

    @PostMapping("/authorize")
    public CardAuthResponse authorize(@RequestBody CardAuthRequest request) {
        return cardService.authorize(request);
    }

    /**
     * Clearing file from the network, sent as JSON lines by the gateway (CBS-2421).
     */
    @PostMapping("/settlement")
    public Map<String, Object> settlement(@RequestBody List<CardSettlementRecord> records) {
        return cardSettlementService.settle(records);
    }
}
