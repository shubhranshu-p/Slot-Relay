package com.slotrelay;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BookingControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void invalidRequestsReturn400() throws Exception {
        mvc.perform(post("/api/slots").contentType(MediaType.APPLICATION_JSON)
                .content("{\"resourceName\":\"\",\"startsAt\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.resourceName").exists())
                .andExpect(jsonPath("$.fields.startsAt").exists());
        mvc.perform(post("/api/slots/1/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"invalid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists());
    }

    @Test
    void slotCreationAndDuplicateProtection() throws Exception {
        Instant start = Instant.ofEpochSecond((Instant.now().getEpochSecond() / 1800 + 48) * 1800);
        String payload = json.writeValueAsString(Map.of("resourceName", UUID.randomUUID().toString(), "startsAt", start.toString()));
        mvc.perform(post("/api/slots").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/api/slots").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/slots")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }

    @Test
    void missingSlotReturns404() throws Exception {
        mvc.perform(post("/api/slots/9999999/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@example.com\"}"))
                .andExpect(status().isNotFound());
    }
}
