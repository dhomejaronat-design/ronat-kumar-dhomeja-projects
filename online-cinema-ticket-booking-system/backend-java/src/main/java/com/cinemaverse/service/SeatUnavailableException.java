package com.cinemaverse.service;

/** The seat is already held or booked by someone else. */
public class SeatUnavailableException extends RuntimeException {
    public SeatUnavailableException(String message) {
        super(message);
    }
}
