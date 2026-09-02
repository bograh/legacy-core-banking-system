package com.hpb.cbs.controller;

import com.hpb.cbs.entity.TellerTill;
import com.hpb.cbs.entity.TillMovement;
import com.hpb.cbs.service.TillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Teller tills (CBS-2398).
 */
@RestController
@RequestMapping("/api/tills")
public class TillController {

    @Autowired
    private TillService tillService;

    @GetMapping("/mine")
    public ResponseEntity<TellerTill> mine() {
        TellerTill till = tillService.currentTill();
        return till == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(till);
    }

    @GetMapping("/mine/movements")
    public List<TillMovement> myMovements() {
        return tillService.movements(tillService.currentTill());
    }

    @PostMapping("/open")
    public TellerTill open(@RequestParam String tillCode, @RequestParam BigDecimal openingCash) {
        return tillService.open(tillCode, openingCash);
    }

    @PostMapping("/vault")
    public TellerTill vault(@RequestParam String direction, @RequestParam BigDecimal amount,
                            @RequestParam(required = false) String reference) {
        return tillService.vaultTransfer(direction, amount, reference);
    }

    @PostMapping("/close")
    public TellerTill close(@RequestParam BigDecimal declaredCash) {
        return tillService.close(declaredCash);
    }

    @GetMapping
    public List<TellerTill> forDate(@RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return tillService.tillsFor(date == null ? LocalDate.now() : date);
    }
}
