package com.b2c2.exchange.config;

import com.b2c2.exchange.websocket.MarketDataWebSocketHandler;
import com.b2c2.exchange.websocket.OrderUpdateWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MarketDataWebSocketHandler marketDataHandler;
    private final OrderUpdateWebSocketHandler orderUpdateHandler;

    public WebSocketConfig(MarketDataWebSocketHandler marketDataHandler,
                           OrderUpdateWebSocketHandler orderUpdateHandler) {
        this.marketDataHandler = marketDataHandler;
        this.orderUpdateHandler = orderUpdateHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(marketDataHandler, "/ws/market-data").setAllowedOrigins("*");
        registry.addHandler(orderUpdateHandler, "/ws/order-updates").setAllowedOrigins("*");
    }
}
