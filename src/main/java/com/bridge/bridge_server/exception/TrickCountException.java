package com.bridge.bridge_server.exception;

public class TrickCountException extends Exception {
    public TrickCountException(){
        super("Trick count is incorrect");
    }
}
