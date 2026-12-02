package com.cinemaverse.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * A seat for one showtime. The unique constraint on (showtime, row, col) is what makes
 * double booking impossible: if two customers grab the same seat at the same moment,
 * the database accepts the first insert and rejects the second.
 */
@Entity
@Table(name = "ticket",
        uniqueConstraints = @UniqueConstraint(name = "uk_ticket_seat",
                columnNames = {"showtime_id", "seat_row", "seat_col"}))
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "showtime_id")
    private Showtime showtime;

    @Column(name = "seat_row", nullable = false)
    private int seatRow;

    @Column(name = "seat_col", nullable = false)
    private int seatCol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStatus status;

    @Column(nullable = false)
    private String email;

    /** Price in whole cents, copied from the showtime when the seat was held. */
    @Column(nullable = false)
    private long priceCents;

    /** When a HELD seat is released if it is not paid for. Null once BOOKED. */
    private Instant holdUntil;

    /** Optimistic locking: stops two requests from confirming or cancelling the same ticket at once. */
    @Version
    private long version;

    protected Ticket() {
    }

    public static Ticket hold(Showtime showtime, int row, int col, String email, Instant holdUntil) {
        Ticket t = new Ticket();
        t.showtime = showtime;
        t.seatRow = row;
        t.seatCol = col;
        t.email = email;
        t.priceCents = showtime.getPriceCents();
        t.status = TicketStatus.HELD;
        t.holdUntil = holdUntil;
        return t;
    }

    public boolean isExpired(Instant now) {
        return status == TicketStatus.HELD && holdUntil != null && !now.isBefore(holdUntil);
    }

    public void confirm() {
        this.status = TicketStatus.BOOKED;
        this.holdUntil = null;
    }

    public Long getId() { return id; }
    public Showtime getShowtime() { return showtime; }
    public int getSeatRow() { return seatRow; }
    public int getSeatCol() { return seatCol; }
    public TicketStatus getStatus() { return status; }
    public String getEmail() { return email; }
    public long getPriceCents() { return priceCents; }
    public Instant getHoldUntil() { return holdUntil; }
}
