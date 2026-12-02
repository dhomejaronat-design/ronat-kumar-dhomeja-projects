package com.cinemaverse.web;

import com.cinemaverse.service.BookingService;
import com.cinemaverse.service.CatalogService;
import com.cinemaverse.service.SeatStatus;
import com.cinemaverse.web.Dtos.ShowtimeRequest;
import com.cinemaverse.web.Dtos.ShowtimeResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/showtimes")
public class ShowtimeController {

    private final CatalogService catalog;
    private final BookingService booking;

    public ShowtimeController(CatalogService catalog, BookingService booking) {
        this.catalog = catalog;
        this.booking = booking;
    }

    @GetMapping
    public List<ShowtimeResponse> forFilm(@RequestParam Long filmId) {
        return catalog.showtimesForFilm(filmId).stream().map(ShowtimeResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ShowtimeResponse get(@PathVariable Long id) {
        return ShowtimeResponse.from(catalog.showtime(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShowtimeResponse create(@Valid @RequestBody ShowtimeRequest request) {
        return ShowtimeResponse.from(catalog.addShowtime(
                request.filmId(), request.hallId(), request.startsAt(), request.priceCents()));
    }

    /** Seat map as rows of AVAILABLE / HELD / BOOKED, for drawing the seat picker. */
    @GetMapping("/{id}/seats")
    public List<List<SeatStatus>> seats(@PathVariable Long id) {
        return booking.seatMap(id);
    }
}
