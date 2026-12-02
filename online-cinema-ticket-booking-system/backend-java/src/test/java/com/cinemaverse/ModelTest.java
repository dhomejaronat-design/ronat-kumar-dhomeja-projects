package com.cinemaverse;

import static org.assertj.core.api.Assertions.assertThat;

import com.cinemaverse.model.CinemaHall;
import com.cinemaverse.model.Film;
import com.cinemaverse.model.Showtime;
import com.cinemaverse.model.Ticket;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Plain unit tests for the rules that live on the entities themselves. */
class ModelTest {

    private final Instant now = Instant.parse("2027-06-01T12:00:00Z");
    private final CinemaHall hall = new CinemaHall("Hall 1", 5, 8);
    private final Showtime showtime = new Showtime(
            new Film("Dune", 155, "Sci-Fi", "English", "Denis Villeneuve"), hall, now.plus(Duration.ofHours(1)), 1099);

    @Test
    void hallKnowsWhichSeatsExist() {
        assertThat(hall.hasSeat(1, 1)).isTrue();
        assertThat(hall.hasSeat(5, 8)).isTrue();
        assertThat(hall.hasSeat(6, 1)).isFalse();
        assertThat(hall.hasSeat(1, 9)).isFalse();
        assertThat(hall.hasSeat(0, 1)).isFalse();
    }

    @Test
    void priceIsExactInCents() {
        assertThat(showtime.price()).isEqualByComparingTo(new BigDecimal("10.99"));
    }

    @Test
    void holdExpiresExactlyAtItsDeadline() {
        Ticket t = Ticket.hold(showtime, 1, 1, "a@example.com", now.plus(Duration.ofMinutes(10)));

        assertThat(t.isExpired(now.plus(Duration.ofMinutes(9)))).isFalse();
        assertThat(t.isExpired(now.plus(Duration.ofMinutes(10)))).isTrue();
    }

    @Test
    void confirmedTicketNeverExpires() {
        Ticket t = Ticket.hold(showtime, 1, 1, "a@example.com", now.plus(Duration.ofMinutes(10)));
        t.confirm();

        assertThat(t.isExpired(now.plus(Duration.ofDays(1)))).isFalse();
    }
}
