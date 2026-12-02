package com.cinemaverse.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** One screening of a film in a hall (called a "broadcast" in the original Node.js version). */
@Entity
@Table(name = "showtime")
public class Showtime {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "film_id")
    private Film film;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "hall_id")
    private CinemaHall hall;

    @Column(nullable = false)
    private Instant startsAt;

    /** Ticket price in whole cents, so money never has rounding errors. */
    @Column(nullable = false)
    private long priceCents;

    protected Showtime() {
    }

    public Showtime(Film film, CinemaHall hall, Instant startsAt, long priceCents) {
        this.film = film;
        this.hall = hall;
        this.startsAt = startsAt;
        this.priceCents = priceCents;
    }

    public boolean hasStarted(Instant now) {
        return !now.isBefore(startsAt);
    }

    public BigDecimal price() {
        return BigDecimal.valueOf(priceCents, 2);
    }

    public Long getId() { return id; }
    public Film getFilm() { return film; }
    public CinemaHall getHall() { return hall; }
    public Instant getStartsAt() { return startsAt; }
    public long getPriceCents() { return priceCents; }
}
