package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.PrizeType;

import java.util.Objects;

public record PrizeAward(
        PrizeType prizeType,
        long rawPrizePence,
        boolean eligibleForShortfallFreePlays
) {

    public static final PrizeAward NONE = new PrizeAward(PrizeType.NONE, 0L, false);

    public PrizeAward {
        Objects.requireNonNull(prizeType, "prizeType must not be null");
        if (rawPrizePence < 0) {
            throw new IllegalArgumentException("rawPrizePence must not be negative");
        }
    }
}
