package com.cinemaverse.web;

import com.cinemaverse.service.CatalogService;
import com.cinemaverse.web.Dtos.FilmRequest;
import com.cinemaverse.web.Dtos.FilmResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/films")
public class FilmController {

    private final CatalogService catalog;

    public FilmController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<FilmResponse> list() {
        return catalog.allFilms().stream().map(FilmResponse::from).toList();
    }

    @GetMapping("/{id}")
    public FilmResponse get(@PathVariable Long id) {
        return FilmResponse.from(catalog.film(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FilmResponse create(@Valid @RequestBody FilmRequest request) {
        return FilmResponse.from(catalog.saveFilm(request.toFilm()));
    }

    @PutMapping("/{id}")
    public FilmResponse update(@PathVariable Long id, @Valid @RequestBody FilmRequest request) {
        return FilmResponse.from(catalog.updateFilm(id, request.toFilm()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        catalog.deleteFilm(id);
    }
}
