package com.b2c2.exchange.model.ws;

import java.util.List;

public class SubscribeRequest {

    private String action;
    private List<String> instruments;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public List<String> getInstruments() { return instruments; }
    public void setInstruments(List<String> instruments) { this.instruments = instruments; }
}
