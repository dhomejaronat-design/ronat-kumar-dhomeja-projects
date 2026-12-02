package com.cinemaverse.service;

/** The customer took too long to pay and the seat was released. */
public class HoldExpiredException extends RuntimeException {
    public HoldExpiredException(String message) {
        super(message);
    }
}
