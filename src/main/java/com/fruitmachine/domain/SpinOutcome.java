package com.fruitmachine.domain;

import java.util.List;
import java.util.Objects;

public record SpinOutcome(List<Colour> slots, PrizeType prizeType) {

    public SpinOutcome {
        Objects.requireNonNull(slots, "slots must not be null");
        Objects.requireNonNull(prizeType, "prizeType must not be null");
        slots = List.copyOf(slots);
    }

    public boolean isJackpot() {
        return prizeType == PrizeType.JACKPOT;
    }
}
