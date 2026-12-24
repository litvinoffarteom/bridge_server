package com.bridge.bridge_server.common.bid;

public record BridgePass() implements BridgeBid {
    @Override
    public String toString() {
        return "Pass";
    }
}
