package com.cinemaverse.web;

import com.cinemaverse.model.CinemaHall;
import com.cinemaverse.model.Film;
import com.cinemaverse.model.Showtime;
import com.cinemaverse.model.Ticket;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;

/** Request and response shapes for the REST API. Entities never leave the service layer directly. */
public final class Dtos {

    private Dtos() {
    }

    public record FilmRequest(
            @NotBlank String name,
            @Positive int durationMinutes,
            String category,
            String language,
            String director,
            String description,
            String poster,
            String trailer) {

        public Film toFilm() {
            Film film = new Film(name, durationMinutes, category, language, director);
            film.setDescription(description);
            film.setPoster(poster);
            film.setTrailer(trailer);
            return film;
        }
    }

    public record FilmResponse(Long id, String name, int durationMinutes, String category,
                               String language, String director, String description,
                               String poster, String trailer) {
        public static FilmResponse from(Film f) {
            return new FilmResponse(f.getId(), f.getName(), f.getDurationMinutes(), f.getCategory(),
                    f.getLanguage(), f.getDirector(), f.getDescription(), f.getPoster(), f.getTrailer());
        }
    }

    public record HallRequest(@NotBlank String name, @Min(1) @Max(50) int seatRows, @Min(1) @Max(50) int seatCols) {
    }

    public record HallResponse(Long id, String name, int seatRows, int seatCols) {
        public static HallResponse from(CinemaHall h) {
            return new HallResponse(h.getId(), h.getName(), h.getSeatRows(), h.getSeatCols());
        }
    }

    public record ShowtimeRequest(@NotNull Long filmId, @NotNull Long hallId,
                                  @NotNull Instant startsAt, @Positive long priceCents) {
    }

    public record ShowtimeResponse(Long id, Long filmId, String filmName, Long hallId,
                                   String hallName, Instant startsAt, long priceCents) {
        public static ShowtimeResponse from(Showtime s) {
            return new ShowtimeResponse(s.getId(), s.getFilm().getId(), s.getFilm().getName(),
                    s.getHall().getId(), s.getHall().getName(), s.getStartsAt(), s.getPriceCents());
        }
    }

    public record HoldRequest(@NotNull Long showtimeId, @Min(1) int row, @Min(1) int col,
                              @NotBlank @Email String email) {
    }

    public record TicketResponse(Long id, Long showtimeId, int row, int col, String status,
                                 String email, long priceCents, Instant holdUntil) {
        public static TicketResponse from(Ticket t) {
            return new TicketResponse(t.getId(), t.getShowtime().getId(), t.getSeatRow(), t.getSeatCol(),
                    t.getStatus().name(), t.getEmail(), t.getPriceCents(), t.getHoldUntil());
        }
    }
}
