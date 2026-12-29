package com.fruitmachine.web;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.MachineConfig;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Configuration payload for creating or reconfiguring a fruit machine")
public record ConfigureMachineRequest(
        @Schema(description = "Number of slots on the machine", example = "4")
        @NotNull(message = "slotCount is required")
        @Min(value = MachineConfig.MIN_SLOT_COUNT, message = "slotCount must be at least 2")
        @Max(value = MachineConfig.MAX_SLOT_COUNT, message = "slotCount must not exceed 100000")
        Integer slotCount,

        @Schema(description = "Distinct colour palette available to each slot", example = "[\"black\",\"white\",\"green\",\"yellow\"]")
        @NotNull(message = "colours is required")
        @Size(min = MachineConfig.MIN_COLOUR_COUNT, max = MachineConfig.MAX_COLOUR_COUNT,
                message = "colours must contain between 2 and 10000 entries")
        List<@NotBlank(message = "colour must not be blank")
                @Size(max = Colour.MAX_LENGTH, message = "colour must not exceed 64 characters") String> colours,

        @Schema(description = "Adjacent matching slots required for a small prize (k); defaults to 2", example = "2")
        @Min(value = MachineConfig.MIN_SMALL_PRIZE_ADJACENT_COUNT,
                message = "smallPrizeAdjacentCount must be at least 2")
        Integer smallPrizeAdjacentCount,

        @Schema(description = "Cost of a single paid spin in minor units (pence)", example = "100")
        @NotNull(message = "playCostPence is required")
        @Min(value = 1, message = "playCostPence must be at least 1")
        @Max(value = MachineConfig.MAX_PLAY_COST_PENCE,
                message = "playCostPence exceeds maximum safe value")
        Long playCostPence,

        @Schema(description = "Starting machine float in minor units (pence)", example = "10000")
        @NotNull(message = "startingFloatPence is required")
        @Min(value = 0, message = "startingFloatPence must not be negative")
        Long startingFloatPence
) {

    public MachineConfig toDomainConfig() {
        List<Colour> domainColours = colours.stream()
                .map(Colour::new)
                .toList();
        int k = smallPrizeAdjacentCount != null
                ? smallPrizeAdjacentCount
                : MachineConfig.DEFAULT_SMALL_PRIZE_ADJACENT_COUNT;
        return new MachineConfig(slotCount, domainColours, k, playCostPence);
    }
}
