package com.cinemaverse.web;

import com.cinemaverse.service.CatalogService;
import com.cinemaverse.web.Dtos.HallRequest;
import com.cinemaverse.web.Dtos.HallResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/halls")
public class HallController {

    private final CatalogService catalog;

    public HallController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<HallResponse> list() {
        return catalog.allHalls().stream().map(HallResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HallResponse create(@Valid @RequestBody HallRequest request) {
        return HallResponse.from(catalog.addHall(request.name(), request.seatRows(), request.seatCols()));
    }
}
