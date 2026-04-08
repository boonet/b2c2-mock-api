package com.b2c2.exchange.service;

import com.b2c2.exchange.config.ExchangeProperties;
import com.b2c2.exchange.model.Instrument;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class InstrumentService {

    private final ExchangeProperties properties;

    public InstrumentService(ExchangeProperties properties) {
        this.properties = properties;
    }

    public List<Instrument> getAllInstruments() {
        return properties.getInstruments();
    }

    public Optional<Instrument> getInstrument(String name) {
        return properties.getInstruments().stream()
                .filter(i -> i.getName().equals(name))
                .findFirst();
    }

    public boolean isValidInstrument(String name) {
        return getInstrument(name).isPresent();
    }
}
