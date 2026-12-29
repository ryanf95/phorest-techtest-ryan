package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.PrizeType;

import java.util.Optional;

/**
 * Jackpot: all slots show the same colour -> pays out the entire float.
 * Shortfall free plays explicitly do not apply to a jackpot.
 */
public final class JackpotRule implements PrizeRule {

    @Override
    public Optional<PrizeAward> evaluate(PrizeEvaluationContext context) {
        if (!context.analysis().allSame()) {
            return Optional.empty();
        }
        return Optional.of(new PrizeAward(PrizeType.JACKPOT, context.currentFloatPence(), false));
    }
}
