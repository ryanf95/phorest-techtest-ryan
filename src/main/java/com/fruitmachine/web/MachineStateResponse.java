package com.fruitmachine.web;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.service.MachineSnapshot;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Current state and configuration of a fruit machine")
public record MachineStateResponse(
        String id,
        int slotCount,
        List<String> colours,
        int smallPrizeAdjacentCount,
        long playCostPence,
        long floatPence,
        long freePlaysAvailable,
        boolean fullHousePossible
) {

    public static MachineStateResponse from(MachineSnapshot snapshot) {
        return new MachineStateResponse(
                snapshot.id(),
                snapshot.config().slotCount(),
                snapshot.config().colours().stream().map(Colour::value).toList(),
                snapshot.config().smallPrizeAdjacentCount(),
                snapshot.config().playCostPence(),
                snapshot.floatPence(),
                snapshot.freePlaysAvailable(),
                snapshot.isFullHousePossible()
        );
    }
}
