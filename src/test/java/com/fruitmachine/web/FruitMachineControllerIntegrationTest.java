package com.fruitmachine.web;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.SecureRandomSlotSpinner;
import com.fruitmachine.domain.SlotSpinner;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FruitMachineControllerIntegrationTest {

    @TestConfiguration
    static class WebTestSpinnerConfig {
        static final AtomicReference<SlotSpinner> DELEGATE =
                new AtomicReference<>(new SecureRandomSlotSpinner());

        @Bean
        @Primary
        SlotSpinner webTestSlotSpinner() {
            return (slotCount, colours) -> DELEGATE.get().spin(slotCount, colours);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MeterRegistry meterRegistry;

    @AfterEach
    void resetSpinner() {
        WebTestSpinnerConfig.DELEGATE.set(new SecureRandomSlotSpinner());
    }

    @Test
    void listsAndReadsDefaultMachineState() throws Exception {
        mockMvc.perform(get("/api/v1/machines"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItems("default")));

        mockMvc.perform(get("/api/v1/machines/default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("default"))
                .andExpect(jsonPath("$.slotCount").value(4))
                .andExpect(jsonPath("$.colours", hasSize(4)))
                .andExpect(jsonPath("$.smallPrizeAdjacentCount").value(2))
                .andExpect(jsonPath("$.playCostPence").value(100))
                .andExpect(jsonPath("$.floatPence").value(10000))
                .andExpect(jsonPath("$.freePlaysAvailable").value(0))
                .andExpect(jsonPath("$.fullHousePossible").value(true));
    }

    @Test
    void configuresPlaysAndRecordsObservabilityMetrics() throws Exception {
        String id = "web-" + UUID.randomUUID().toString().substring(0, 8);

        // Configure with omitted smallPrizeAdjacentCount (defaults to k = 2)
        String configJson = """
                {
                  "slotCount": 4,
                  "colours": ["black", "white", "green", "yellow"],
                  "playCostPence": 100,
                  "startingFloatPence": 150
                }
                """;

        mockMvc.perform(put("/api/v1/machines/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.smallPrizeAdjacentCount").value(2))
                .andExpect(jsonPath("$.floatPence").value(150));

        // Deterministic small prize -> shortfall 250 -> 3 free plays credited
        WebTestSpinnerConfig.DELEGATE.set((count, colours) ->
                List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN));

        double playsBefore = counterValue("fruitmachine.plays.total", "prizeType", "SMALL_PRIZE", "freePlayUsed", "false");
        double payoutsBefore = counterValue("fruitmachine.payout.pence.total");
        double freePlaysBefore = counterValue("fruitmachine.freeplays.credited.total");

        mockMvc.perform(post("/api/v1/machines/{id}/play", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.machineId").value(id))
                .andExpect(jsonPath("$.slotCount").value(4))
                .andExpect(jsonPath("$.slotsIncluded").value(true))
                .andExpect(jsonPath("$.slots", hasSize(4)))
                .andExpect(jsonPath("$.prizeType").value("SMALL_PRIZE"))
                .andExpect(jsonPath("$.payoutPence").value(250))
                .andExpect(jsonPath("$.shortfallPence").value(250))
                .andExpect(jsonPath("$.freePlaysCredited").value(3))
                .andExpect(jsonPath("$.freePlayUsed").value(false))
                .andExpect(jsonPath("$.remainingFloatPence").value(0))
                .andExpect(jsonPath("$.freePlaysRemaining").value(3));

        assertThat(counterValue("fruitmachine.plays.total", "prizeType", "SMALL_PRIZE", "freePlayUsed", "false"))
                .isEqualTo(playsBefore + 1.0);
        assertThat(counterValue("fruitmachine.payout.pence.total"))
                .isEqualTo(payoutsBefore + 250.0);
        assertThat(counterValue("fruitmachine.freeplays.credited.total"))
                .isEqualTo(freePlaysBefore + 3.0);
    }

    @Test
    void omitsSlotsAutomaticallyOnLargeMachineAndAllowsExplicitOverride() throws Exception {
        String id = "big-" + UUID.randomUUID().toString().substring(0, 8);
        String configJson = """
                {
                  "slotCount": 1500,
                  "colours": ["black", "white", "green", "yellow"],
                  "smallPrizeAdjacentCount": 3,
                  "playCostPence": 100,
                  "startingFloatPence": 5000
                }
                """;

        mockMvc.perform(put("/api/v1/machines/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullHousePossible").value(false));

        // Omitted includeSlots -> automatically omitted above 1000 slots
        mockMvc.perform(post("/api/v1/machines/{id}/play", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotCount").value(1500))
                .andExpect(jsonPath("$.slotsIncluded").value(false))
                .andExpect(jsonPath("$.slots").value(nullValue()));

        // Explicit includeSlots=true -> includes all 1500 slots
        mockMvc.perform(post("/api/v1/machines/{id}/play", id).param("includeSlots", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotsIncluded").value(true))
                .andExpect(jsonPath("$.slots", hasSize(1500)));
    }

    @Test
    void returnsRfc7807ProblemDetailsForNotFoundValidationAndMalformedJson() throws Exception {
        // 404 Not Found
        mockMvc.perform(get("/api/v1/machines/missing-machine"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Machine Not Found"));

        // 400 Bean Validation errors
        String invalidPayload = """
                {
                  "slotCount": 1,
                  "colours": ["onlyone"],
                  "playCostPence": 0,
                  "startingFloatPence": -10
                }
                """;
        mockMvc.perform(put("/api/v1/machines/invalid-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.slotCount").exists())
                .andExpect(jsonPath("$.errors.colours").exists())
                .andExpect(jsonPath("$.errors.playCostPence").exists())
                .andExpect(jsonPath("$.errors.startingFloatPence").exists());

        // 400 Domain invariant violation (duplicate colours)
        String duplicateColours = """
                {
                  "slotCount": 4,
                  "colours": ["Red", "red", "blue"],
                  "smallPrizeAdjacentCount": 2,
                  "playCostPence": 100,
                  "startingFloatPence": 1000
                }
                """;
        mockMvc.perform(put("/api/v1/machines/dup-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateColours))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", containsString("duplicate")));

        // 400 Invalid machine ID characters
        mockMvc.perform(get("/api/v1/machines/bad$id"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // 400 Malformed JSON without leaking internal parser class names
        mockMvc.perform(put("/api/v1/machines/malformed-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not valid json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", not(containsString("jackson"))));
    }

    @Test
    void exposesHealthAndMetricsButNotSensitiveActuatorEndpoints() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isNotFound());
    }

    private double counterValue(String name, String... tags) {
        var counter = meterRegistry.find(name).tags(tags).counter();
        return counter == null ? 0.0 : counter.count();
    }
}
