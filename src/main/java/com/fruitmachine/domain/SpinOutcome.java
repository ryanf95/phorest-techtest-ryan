package com.fruitmachine.domain;

import java.util.List;
import java.util.Objects;

public record SpinOutcome(
        List<Colour> slots,
        PrizeType prizeType,
        long payoutPence,
        long shortfallPence,
        long freePlaysCredited,
        boolean freePlayUsed,
        long remainingFloatPence,
        long freePlaysRemaining
) {

    public SpinOutcome {
        Objects.requireNonNull(slots, "slots must not be null");
        Objects.requireNonNull(prizeType, "prizeType must not be null");
        if (payoutPence < 0 || shortfallPence < 0 || freePlaysCredited < 0
                || remainingFloatPence < 0 || freePlaysRemaining < 0) {
            throw new IllegalArgumentException("Monetary and free-play amounts must not be negative");
        }
        slots = List.copyOf(slots);
    }

    public boolean isJackpot() {
        return prizeType == PrizeType.JACKPOT;
    }
}
