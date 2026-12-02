package com.cinemaverse.repository;

import com.cinemaverse.model.Ticket;
import com.cinemaverse.model.TicketStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findByShowtimeId(Long showtimeId);

    List<Ticket> findByEmailOrderByIdDesc(String email);

    /** Frees seats whose hold ran out, so other customers can take them. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Ticket t where t.showtime.id = :showtimeId "
            + "and t.status = :status and t.holdUntil <= :now")
    int deleteExpiredHolds(@Param("showtimeId") Long showtimeId,
                           @Param("status") TicketStatus status,
                           @Param("now") Instant now);
}
