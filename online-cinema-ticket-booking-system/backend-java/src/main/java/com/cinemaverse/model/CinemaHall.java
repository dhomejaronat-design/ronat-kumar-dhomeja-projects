package com.cinemaverse.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A cinema hall with a fixed grid of seats (rows x columns). */
@Entity
@Table(name = "cinema_hall")
public class CinemaHall {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int seatRows;

    @Column(nullable = false)
    private int seatCols;

    protected CinemaHall() {
    }

    public CinemaHall(String name, int seatRows, int seatCols) {
        this.name = name;
        this.seatRows = seatRows;
        this.seatCols = seatCols;
    }

    public boolean hasSeat(int row, int col) {
        return row >= 1 && row <= seatRows && col >= 1 && col <= seatCols;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getSeatRows() { return seatRows; }
    public int getSeatCols() { return seatCols; }
}
