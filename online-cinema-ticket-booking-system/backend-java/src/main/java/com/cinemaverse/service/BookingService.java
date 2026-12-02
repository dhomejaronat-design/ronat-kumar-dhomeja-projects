package com.cinemaverse.service;

import com.cinemaverse.model.CinemaHall;
import com.cinemaverse.model.Showtime;
import com.cinemaverse.model.Ticket;
import com.cinemaverse.model.TicketStatus;
import com.cinemaverse.repository.ShowtimeRepository;
import com.cinemaverse.repository.TicketRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seat booking rules:
 * 1. A customer first HOLDS a seat for a few minutes while paying.
 * 2. They CONFIRM the hold to turn it into a booked ticket.
 * 3. Holds that are not confirmed in time expire and the seat becomes free again.
 * Two customers can never end up with the same seat: the database unique constraint
 * on (showtime, row, col) rejects the second insert, even under heavy concurrent load.
 */
@Service
public class BookingService {

    private final ShowtimeRepository showtimes;
    private final TicketRepository tickets;
    private final Clock clock;
    private final Duration holdDuration;

    public BookingService(ShowtimeRepository showtimes,
                          TicketRepository tickets,
                          Clock clock,
                          @Value("${booking.hold-minutes:10}") long holdMinutes) {
        this.showtimes = showtimes;
        this.tickets = tickets;
        this.clock = clock;
        this.holdDuration = Duration.ofMinutes(holdMinutes);
    }

    @Transactional
    public Ticket holdSeat(Long showtimeId, int row, int col, String email) {
        Instant now = clock.instant();
        Showtime showtime = findShowtime(showtimeId);

        if (showtime.hasStarted(now)) {
            throw new InvalidRequestException("This showtime has already started");
        }
        CinemaHall hall = showtime.getHall();
        if (!hall.hasSeat(row, col)) {
            throw new InvalidRequestException("Seat " + row + "-" + col + " does not exist in "
                    + hall.getName() + " (" + hall.getSeatRows() + " x " + hall.getSeatCols() + ")");
        }

        tickets.deleteExpiredHolds(showtimeId, TicketStatus.HELD, now);

        try {
            return tickets.saveAndFlush(Ticket.hold(showtime, row, col, email, now.plus(holdDuration)));
        } catch (DataIntegrityViolationException | ConcurrencyFailureException e) {
            // Another customer got this seat first (unique constraint hit, or their insert still holds the row lock).
            throw new SeatUnavailableException("Seat " + row + "-" + col + " is already taken");
        }
    }

    /** Confirming twice returns the same booked ticket, so a retried request is safe. */
    @Transactional(noRollbackFor = HoldExpiredException.class)
    public Ticket confirm(Long ticketId, String email) {
        Ticket ticket = findOwnedTicket(ticketId, email);
        if (ticket.getStatus() == TicketStatus.BOOKED) {
            return ticket;
        }
        if (ticket.isExpired(clock.instant())) {
            tickets.delete(ticket);
            throw new HoldExpiredException("Your hold on this seat expired, please pick a seat again");
        }
        ticket.confirm();
        return tickets.saveAndFlush(ticket);
    }

    @Transactional
    public void cancel(Long ticketId, String email) {
        Ticket ticket = findOwnedTicket(ticketId, email);
        if (ticket.getShowtime().hasStarted(clock.instant())) {
            throw new InvalidRequestException("Tickets cannot be cancelled after the showtime starts");
        }
        tickets.delete(ticket);
    }

    /** Seat map for a showtime, row by row. Expired holds show as available. */
    @Transactional(readOnly = true)
    public List<List<SeatStatus>> seatMap(Long showtimeId) {
        Showtime showtime = findShowtime(showtimeId);
        Instant now = clock.instant();

        Map<String, SeatStatus> taken = new HashMap<>();
        for (Ticket t : tickets.findByShowtimeId(showtimeId)) {
            if (!t.isExpired(now)) {
                SeatStatus status = t.getStatus() == TicketStatus.BOOKED ? SeatStatus.BOOKED : SeatStatus.HELD;
                taken.put(t.getSeatRow() + "-" + t.getSeatCol(), status);
            }
        }

        CinemaHall hall = showtime.getHall();
        List<List<SeatStatus>> map = new ArrayList<>();
        for (int r = 1; r <= hall.getSeatRows(); r++) {
            List<SeatStatus> rowSeats = new ArrayList<>();
            for (int c = 1; c <= hall.getSeatCols(); c++) {
                rowSeats.add(taken.getOrDefault(r + "-" + c, SeatStatus.AVAILABLE));
            }
            map.add(rowSeats);
        }
        return map;
    }

    @Transactional(readOnly = true)
    public List<Ticket> ticketsFor(String email) {
        return tickets.findByEmailOrderByIdDesc(email);
    }

    private Showtime findShowtime(Long id) {
        return showtimes.findById(id)
                .orElseThrow(() -> new NotFoundException("Showtime " + id + " not found"));
    }

    private Ticket findOwnedTicket(Long ticketId, String email) {
        Ticket ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new NotFoundException("Ticket " + ticketId + " not found"));
        if (!ticket.getEmail().equalsIgnoreCase(email)) {
            // Same answer as a missing ticket, so nobody can probe other people's bookings.
            throw new NotFoundException("Ticket " + ticketId + " not found");
        }
        return ticket;
    }
}
