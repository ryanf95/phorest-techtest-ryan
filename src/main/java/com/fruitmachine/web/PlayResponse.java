package com.fruitmachine.web;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.PrizeType;
import com.fruitmachine.domain.SpinOutcome;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Outcome of a single play on a fruit machine")
public record PlayResponse(
        String machineId,
        int slotCount,
        @Schema(description = "Whether the slots array is populated (auto-omitted above 1000 slots unless includeSlots=true)")
        boolean slotsIncluded,
        List<String> slots,
        PrizeType prizeType,
        long payoutPence,
        long shortfallPence,
        long freePlaysCredited,
        boolean freePlayUsed,
        long remainingFloatPence,
        long freePlaysRemaining
) {

    public static final int DEFAULT_MAX_INLINE_SLOTS = 1_000;

    public static PlayResponse from(String machineId, SpinOutcome outcome, Boolean includeSlots) {
        int slotCount = outcome.slots().size();
        boolean shouldInclude = includeSlots != null
                ? includeSlots
                : slotCount <= DEFAULT_MAX_INLINE_SLOTS;

        List<String> renderedSlots = shouldInclude
                ? outcome.slots().stream().map(Colour::value).toList()
                : null;

        return new PlayResponse(
                machineId,
                slotCount,
                shouldInclude,
                renderedSlots,
                outcome.prizeType(),
                outcome.payoutPence(),
                outcome.shortfallPence(),
                outcome.freePlaysCredited(),
                outcome.freePlayUsed(),
                outcome.remainingFloatPence(),
                outcome.freePlaysRemaining()
        );
    }
}
