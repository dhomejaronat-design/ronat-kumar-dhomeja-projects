package com.cinemaverse.service;

import com.cinemaverse.model.CinemaHall;
import com.cinemaverse.model.Film;
import com.cinemaverse.model.Showtime;
import com.cinemaverse.repository.CinemaHallRepository;
import com.cinemaverse.repository.FilmRepository;
import com.cinemaverse.repository.ShowtimeRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Films, halls and showtimes: the parts admins manage. */
@Service
public class CatalogService {

    private final FilmRepository films;
    private final CinemaHallRepository halls;
    private final ShowtimeRepository showtimes;

    public CatalogService(FilmRepository films, CinemaHallRepository halls, ShowtimeRepository showtimes) {
        this.films = films;
        this.halls = halls;
        this.showtimes = showtimes;
    }

    @Transactional(readOnly = true)
    public List<Film> allFilms() {
        return films.findAll();
    }

    @Transactional(readOnly = true)
    public Film film(Long id) {
        return films.findById(id).orElseThrow(() -> new NotFoundException("Film " + id + " not found"));
    }

    @Transactional
    public Film saveFilm(Film film) {
        return films.save(film);
    }

    @Transactional
    public Film updateFilm(Long id, Film changes) {
        Film film = film(id);
        film.setName(changes.getName());
        film.setDurationMinutes(changes.getDurationMinutes());
        film.setCategory(changes.getCategory());
        film.setLanguage(changes.getLanguage());
        film.setDirector(changes.getDirector());
        film.setDescription(changes.getDescription());
        film.setPoster(changes.getPoster());
        film.setTrailer(changes.getTrailer());
        return film;
    }

    @Transactional
    public void deleteFilm(Long id) {
        films.delete(film(id));
    }

    @Transactional(readOnly = true)
    public List<CinemaHall> allHalls() {
        return halls.findAll();
    }

    @Transactional
    public CinemaHall addHall(String name, int rows, int cols) {
        return halls.save(new CinemaHall(name, rows, cols));
    }

    @Transactional(readOnly = true)
    public List<Showtime> showtimesForFilm(Long filmId) {
        return showtimes.findByFilmIdOrderByStartsAtAsc(filmId);
    }

    @Transactional(readOnly = true)
    public Showtime showtime(Long id) {
        return showtimes.findById(id).orElseThrow(() -> new NotFoundException("Showtime " + id + " not found"));
    }

    @Transactional
    public Showtime addShowtime(Long filmId, Long hallId, Instant startsAt, long priceCents) {
        Film film = film(filmId);
        CinemaHall hall = halls.findById(hallId)
                .orElseThrow(() -> new NotFoundException("Hall " + hallId + " not found"));
        return showtimes.save(new Showtime(film, hall, startsAt, priceCents));
    }
}
