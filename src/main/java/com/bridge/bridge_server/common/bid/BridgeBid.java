package com.bridge.bridge_server.common.bid;

/**
 * Заявка в торговле: пас, контракт, контра или реконтра
 */
public sealed interface BridgeBid
        permits BridgePass, BridgeDouble, BridgeRedouble, BridgeBidContract {

    default boolean isPass() {
        return this instanceof BridgePass;
    }

    default boolean isDouble() {
        return this instanceof BridgeDouble;
    }

    default boolean isRedouble() {
        return this instanceof BridgeRedouble;
    }

    default boolean isContract() {
        return this instanceof BridgeBidContract;
    }
}
