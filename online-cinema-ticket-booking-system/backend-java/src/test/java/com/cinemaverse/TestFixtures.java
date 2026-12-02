package com.cinemaverse;

import com.cinemaverse.model.CinemaHall;
import com.cinemaverse.model.Film;
import com.cinemaverse.model.Showtime;
import com.cinemaverse.repository.CinemaHallRepository;
import com.cinemaverse.repository.FilmRepository;
import com.cinemaverse.repository.ShowtimeRepository;
import com.cinemaverse.repository.TicketRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/** Shared test setup: a fixed start time, a 5 x 5 hall and one showtime two hours from "now". */
@Component
public class TestFixtures {

    public static final Instant START = Instant.parse("2027-06-01T12:00:00Z");

    @TestConfiguration
    public static class ClockOverride {
        @Bean
        @Primary
        public MutableClock testClock() {
            return new MutableClock(START);
        }
    }

    @Autowired private FilmRepository films;
    @Autowired private CinemaHallRepository halls;
    @Autowired private ShowtimeRepository showtimes;
    @Autowired private TicketRepository tickets;
    @Autowired private MutableClock clock;

    /** Empties the database and puts the clock back, since all test classes share one Spring context. */
    public void clear() {
        clock.reset(START);
        tickets.deleteAll();
        showtimes.deleteAll();
        films.deleteAll();
        halls.deleteAll();
    }

    /** Price is 1250 cents ($12.50). */
    public Showtime showtimeInTwoHours() {
        Film film = films.save(new Film("Interstellar", 169, "Sci-Fi", "English", "Christopher Nolan"));
        CinemaHall hall = halls.save(new CinemaHall("Hall 1", 5, 5));
        return showtimes.save(new Showtime(film, hall, START.plus(Duration.ofHours(2)), 1250));
    }
}
