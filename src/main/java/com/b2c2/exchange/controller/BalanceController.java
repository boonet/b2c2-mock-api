package com.b2c2.exchange.controller;

import com.b2c2.exchange.model.Balance;
import com.b2c2.exchange.model.request.DepositRequest;
import com.b2c2.exchange.service.BalanceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/balances")
public class BalanceController {

    private final BalanceService balanceService;

    public BalanceController(BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @GetMapping
    public ResponseEntity<List<Balance>> getBalances() {
        return ResponseEntity.ok(balanceService.getAllBalances());
    }

    @GetMapping("/{currency}")
    public ResponseEntity<Balance> getBalance(@PathVariable String currency) {
        return ResponseEntity.ok(balanceService.getBalance(currency.toUpperCase()));
    }

    @PostMapping("/deposit")
    public ResponseEntity<Balance> deposit(@Valid @RequestBody DepositRequest request) {
        balanceService.deposit(request.getCurrency().toUpperCase(), request.getAmount());
        return ResponseEntity.ok(balanceService.getBalance(request.getCurrency().toUpperCase()));
    }
}
