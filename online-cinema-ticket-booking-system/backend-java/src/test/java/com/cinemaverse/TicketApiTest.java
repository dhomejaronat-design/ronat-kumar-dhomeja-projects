package com.cinemaverse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cinemaverse.model.Showtime;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the HTTP layer: status codes and JSON a front end would see. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestFixtures.ClockOverride.class)
class TicketApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private TestFixtures fixtures;
    @Autowired private MutableClock clock;

    private Showtime showtime;

    @BeforeEach
    void setUp() {
        fixtures.clear();
        showtime = fixtures.showtimeInTwoHours();
    }

    private String holdBody(long showtimeId, int row, int col, String email) {
        return "{\"showtimeId\":" + showtimeId + ",\"row\":" + row + ",\"col\":" + col
                + ",\"email\":\"" + email + "\"}";
    }

    @Test
    void holdReturns201AndTheSameSeatThenReturns409() throws Exception {
        mvc.perform(post("/api/tickets/hold").contentType(MediaType.APPLICATION_JSON)
                        .content(holdBody(showtime.getId(), 2, 2, "amy@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.priceCents").value(1250));

        mvc.perform(post("/api/tickets/hold").contentType(MediaType.APPLICATION_JSON)
                        .content(holdBody(showtime.getId(), 2, 2, "ben@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void badInputReturns400() throws Exception {
        mvc.perform(post("/api/tickets/hold").contentType(MediaType.APPLICATION_JSON)
                        .content(holdBody(showtime.getId(), 0, 2, "not-an-email")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownShowtimeReturns404() throws Exception {
        mvc.perform(post("/api/tickets/hold").contentType(MediaType.APPLICATION_JSON)
                        .content(holdBody(999_999L, 1, 1, "amy@example.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void confirmingAnExpiredHoldReturns410() throws Exception {
        String body = mvc.perform(post("/api/tickets/hold").contentType(MediaType.APPLICATION_JSON)
                        .content(holdBody(showtime.getId(), 1, 1, "amy@example.com")))
                .andReturn().getResponse().getContentAsString();
        JsonNode ticket = json.readTree(body);
        clock.advance(Duration.ofMinutes(10));

        mvc.perform(post("/api/tickets/" + ticket.get("id").asLong() + "/confirm")
                        .param("email", "amy@example.com"))
                .andExpect(status().isGone());
    }

    @Test
    void seatMapEndpointReturnsTheGrid() throws Exception {
        mvc.perform(get("/api/showtimes/" + showtime.getId() + "/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].length()").value(5))
                .andExpect(jsonPath("$[0][0]").value("AVAILABLE"));
    }
}
