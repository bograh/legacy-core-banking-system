package com.hpb.cbs.controller;

import com.hpb.cbs.dto.CardAuthRequest;
import com.hpb.cbs.dto.CardAuthResponse;
import com.hpb.cbs.service.CardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint called by the card network simulator (role NETWORK).
 */
@RestController
@RequestMapping("/api/network")
public class NetworkController {

    @Autowired
    private CardService cardService;

    @PostMapping("/authorize")
    public CardAuthResponse authorize(@RequestBody CardAuthRequest request) {
        return cardService.authorize(request);
    }
}
