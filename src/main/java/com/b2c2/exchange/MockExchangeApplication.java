package com.b2c2.exchange;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MockExchangeApplication {

    public static void main(String[] args) {
        SpringApplication.run(MockExchangeApplication.class, args);
    }
}
