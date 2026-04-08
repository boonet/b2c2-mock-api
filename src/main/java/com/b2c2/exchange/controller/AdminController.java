package com.b2c2.exchange.controller;

import com.b2c2.exchange.service.BalanceService;
import com.b2c2.exchange.service.OrderBookService;
import com.b2c2.exchange.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Administrative endpoint for resetting exchange state between test runs.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final OrderService orderService;
    private final BalanceService balanceService;
    private final OrderBookService orderBookService;

    public AdminController(OrderService orderService,
                           BalanceService balanceService,
                           OrderBookService orderBookService) {
        this.orderService = orderService;
        this.balanceService = balanceService;
        this.orderBookService = orderBookService;
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetExchange() {
        orderService.resetState();
        balanceService.resetBalances();
        orderBookService.seedOrderBooks();
        return ResponseEntity.ok(Map.of("status", "reset_complete"));
    }
}
