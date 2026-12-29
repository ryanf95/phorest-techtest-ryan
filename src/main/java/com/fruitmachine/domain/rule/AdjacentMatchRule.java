package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.PrizeType;

import java.util.Optional;

/**
 * Small prize: k or more adjacent slots show the same colour -> pays 5x play cost.
 */
public final class AdjacentMatchRule implements PrizeRule {

    public static final long PAYOUT_MULTIPLIER = 5L;

    @Override
    public Optional<PrizeAward> evaluate(PrizeEvaluationContext context) {
        if (context.analysis().maxAdjacentRun() < context.smallPrizeAdjacentCount()) {
            return Optional.empty();
        }
        long prize = Math.multiplyExact(PAYOUT_MULTIPLIER, context.playCostPence());
        return Optional.of(new PrizeAward(PrizeType.SMALL_PRIZE, prize, true));
    }
}
