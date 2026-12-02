package com.cinemaverse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cinemaverse.model.Showtime;
import com.cinemaverse.model.Ticket;
import com.cinemaverse.model.TicketStatus;
import com.cinemaverse.repository.TicketRepository;
import com.cinemaverse.service.BookingService;
import com.cinemaverse.service.HoldExpiredException;
import com.cinemaverse.service.InvalidRequestException;
import com.cinemaverse.service.NotFoundException;
import com.cinemaverse.service.SeatStatus;
import com.cinemaverse.service.SeatUnavailableException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestFixtures.ClockOverride.class)
class BookingServiceTest {

    @Autowired private BookingService booking;
    @Autowired private TicketRepository tickets;
    @Autowired private TestFixtures fixtures;
    @Autowired private MutableClock clock;

    private Showtime showtime;

    @BeforeEach
    void setUp() {
        fixtures.clear();
        showtime = fixtures.showtimeInTwoHours();
    }

    @Test
    void holdsAFreeSeatForTenMinutes() {
        Ticket t = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");

        assertThat(t.getStatus()).isEqualTo(TicketStatus.HELD);
        assertThat(t.getHoldUntil()).isEqualTo(TestFixtures.START.plus(Duration.ofMinutes(10)));
    }

    @Test
    void copiesThePriceInWholeCents() {
        Ticket t = booking.holdSeat(showtime.getId(), 1, 1, "amy@example.com");

        assertThat(t.getPriceCents()).isEqualTo(1250);
    }

    @Test
    void rejectsASecondHoldOnTheSameSeat() {
        booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");

        assertThatThrownBy(() -> booking.holdSeat(showtime.getId(), 2, 3, "ben@example.com"))
                .isInstanceOf(SeatUnavailableException.class);
        assertThat(tickets.count()).isEqualTo(1);
    }

    @Test
    void rejectsASeatOutsideTheHall() {
        assertThatThrownBy(() -> booking.holdSeat(showtime.getId(), 6, 1, "amy@example.com"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> booking.holdSeat(showtime.getId(), 1, 0, "amy@example.com"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rejectsHoldsAfterTheShowtimeStarts() {
        clock.advance(Duration.ofHours(2));

        assertThatThrownBy(() -> booking.holdSeat(showtime.getId(), 1, 1, "amy@example.com"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void unknownShowtimeIsNotFound() {
        assertThatThrownBy(() -> booking.holdSeat(999_999L, 1, 1, "amy@example.com"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void confirmTurnsAHoldIntoABooking() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");

        Ticket booked = booking.confirm(held.getId(), "amy@example.com");

        assertThat(booked.getStatus()).isEqualTo(TicketStatus.BOOKED);
        assertThat(booked.getHoldUntil()).isNull();
    }

    @Test
    void confirmingTwiceIsSafe() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");
        booking.confirm(held.getId(), "amy@example.com");

        Ticket again = booking.confirm(held.getId(), "amy@example.com");

        assertThat(again.getStatus()).isEqualTo(TicketStatus.BOOKED);
        assertThat(tickets.count()).isEqualTo(1);
    }

    @Test
    void anExpiredHoldCannotBeConfirmedAndIsRemoved() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");
        clock.advance(Duration.ofMinutes(10));

        assertThatThrownBy(() -> booking.confirm(held.getId(), "amy@example.com"))
                .isInstanceOf(HoldExpiredException.class);
        assertThat(tickets.findById(held.getId())).isEmpty();
    }

    @Test
    void anExpiredHoldFreesTheSeatForTheNextCustomer() {
        booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");
        clock.advance(Duration.ofMinutes(11));

        Ticket t = booking.holdSeat(showtime.getId(), 2, 3, "ben@example.com");

        assertThat(t.getEmail()).isEqualTo("ben@example.com");
        assertThat(tickets.count()).isEqualTo(1);
    }

    @Test
    void aBookedSeatNeverExpires() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");
        booking.confirm(held.getId(), "amy@example.com");
        clock.advance(Duration.ofMinutes(30));

        assertThatThrownBy(() -> booking.holdSeat(showtime.getId(), 2, 3, "ben@example.com"))
                .isInstanceOf(SeatUnavailableException.class);
    }

    @Test
    void anotherCustomerCannotConfirmOrCancelMyTicket() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");

        assertThatThrownBy(() -> booking.confirm(held.getId(), "ben@example.com"))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> booking.cancel(held.getId(), "ben@example.com"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void cancellingFreesTheSeat() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");

        booking.cancel(held.getId(), "amy@example.com");

        assertThat(booking.holdSeat(showtime.getId(), 2, 3, "ben@example.com")).isNotNull();
    }

    @Test
    void cannotCancelAfterTheShowtimeStarts() {
        Ticket held = booking.holdSeat(showtime.getId(), 2, 3, "amy@example.com");
        booking.confirm(held.getId(), "amy@example.com");
        clock.advance(Duration.ofHours(3));

        assertThatThrownBy(() -> booking.cancel(held.getId(), "amy@example.com"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void seatMapShowsAvailableHeldAndBookedSeats() {
        booking.holdSeat(showtime.getId(), 1, 1, "amy@example.com");
        Ticket booked = booking.holdSeat(showtime.getId(), 5, 5, "ben@example.com");
        booking.confirm(booked.getId(), "ben@example.com");

        List<List<SeatStatus>> map = booking.seatMap(showtime.getId());

        assertThat(map).hasSize(5);
        assertThat(map.get(0)).hasSize(5);
        assertThat(map.get(0).get(0)).isEqualTo(SeatStatus.HELD);
        assertThat(map.get(4).get(4)).isEqualTo(SeatStatus.BOOKED);
        assertThat(map.get(2).get(2)).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void seatMapShowsExpiredHoldsAsAvailable() {
        booking.holdSeat(showtime.getId(), 1, 1, "amy@example.com");
        clock.advance(Duration.ofMinutes(15));

        assertThat(booking.seatMap(showtime.getId()).get(0).get(0)).isEqualTo(SeatStatus.AVAILABLE);
    }
}
