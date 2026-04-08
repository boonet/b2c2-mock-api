package com.b2c2.exchange.controller;

import com.b2c2.exchange.model.Instrument;
import com.b2c2.exchange.model.OrderBook;
import com.b2c2.exchange.service.InstrumentService;
import com.b2c2.exchange.service.OrderBookService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class InstrumentController {

    private final InstrumentService instrumentService;
    private final OrderBookService orderBookService;

    public InstrumentController(InstrumentService instrumentService,
                                OrderBookService orderBookService) {
        this.instrumentService = instrumentService;
        this.orderBookService = orderBookService;
    }

    @GetMapping("/instruments")
    public ResponseEntity<List<Instrument>> getInstruments() {
        return ResponseEntity.ok(instrumentService.getAllInstruments());
    }

    @GetMapping("/orderbook/{instrument}")
    public ResponseEntity<OrderBook> getOrderBook(@PathVariable String instrument) {
        return ResponseEntity.ok(orderBookService.getOrderBook(instrument));
    }
}
