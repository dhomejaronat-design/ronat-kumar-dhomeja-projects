package com.cinemaverse;

import static org.assertj.core.api.Assertions.assertThat;

import com.cinemaverse.model.Showtime;
import com.cinemaverse.repository.TicketRepository;
import com.cinemaverse.service.BookingService;
import com.cinemaverse.service.SeatUnavailableException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** The real test of double-booking protection: many customers click the same seat at the same moment. */
@SpringBootTest
@Import(TestFixtures.ClockOverride.class)
class ConcurrentBookingTest {

    private static final int CUSTOMERS = 20;

    @Autowired private BookingService booking;
    @Autowired private TicketRepository tickets;
    @Autowired private TestFixtures fixtures;

    private Showtime showtime;

    @BeforeEach
    void setUp() {
        fixtures.clear();
        showtime = fixtures.showtimeInTwoHours();
    }

    @Test
    void exactlyOneCustomerGetsASeatWhenTwentyRaceForIt() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CUSTOMERS);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < CUSTOMERS; i++) {
            String email = "customer" + i + "@example.com";
            results.add(pool.submit(() -> {
                go.await();
                try {
                    booking.holdSeat(showtime.getId(), 3, 3, email);
                    return true;
                } catch (SeatUnavailableException e) {
                    return false;
                }
            }));
        }
        go.countDown();

        int winners = 0;
        for (Future<Boolean> r : results) {
            if (r.get(30, TimeUnit.SECONDS)) {
                winners++;
            }
        }
        pool.shutdown();

        assertThat(winners).isEqualTo(1);
        assertThat(tickets.count()).isEqualTo(1);
    }

    @Test
    void differentSeatsCanAllBeBookedAtTheSameTime() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(5);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();

        for (int col = 1; col <= 5; col++) {
            int seat = col;
            results.add(pool.submit(() -> {
                go.await();
                return booking.holdSeat(showtime.getId(), 1, seat, "c" + seat + "@example.com");
            }));
        }
        go.countDown();
        for (Future<?> r : results) {
            r.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(tickets.count()).isEqualTo(5);
    }
}
