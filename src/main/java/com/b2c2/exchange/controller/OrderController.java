package com.b2c2.exchange.controller;

import com.b2c2.exchange.model.Order;
import com.b2c2.exchange.model.Trade;
import com.b2c2.exchange.model.request.PlaceOrderRequest;
import com.b2c2.exchange.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<Order> placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        Order order = orderService.placeOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.getOrder(orderId));
    }

    @GetMapping
    public ResponseEntity<List<Order>> listOrders(
            @RequestParam(required = false) String instrument) {
        if (instrument != null) {
            return ResponseEntity.ok(orderService.getOrdersByInstrument(instrument));
        }
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @DeleteMapping("/{orderId}")
    public ResponseEntity<Order> cancelOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.cancelOrder(orderId));
    }

    @GetMapping("/{orderId}/trades")
    public ResponseEntity<List<Trade>> getOrderTrades(@PathVariable UUID orderId) {
        orderService.getOrder(orderId);
        return ResponseEntity.ok(orderService.getTradesForOrder(orderId));
    }

    @GetMapping("/trades")
    public ResponseEntity<List<Trade>> getAllTrades() {
        return ResponseEntity.ok(orderService.getAllTrades());
    }
}
