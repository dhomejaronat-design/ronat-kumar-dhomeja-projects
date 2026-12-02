package com.cinemaverse.repository;

import com.cinemaverse.model.Showtime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    List<Showtime> findByFilmIdOrderByStartsAtAsc(Long filmId);
}
