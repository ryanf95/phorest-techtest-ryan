package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.PrizeType;

import java.util.Optional;

/**
 * Full house: all slots show distinct colours -> pays out half the float (floor division).
 */
public final class FullHouseRule implements PrizeRule {

    @Override
    public Optional<PrizeAward> evaluate(PrizeEvaluationContext context) {
        if (!context.analysis().allDistinct()) {
            return Optional.empty();
        }
        long halfFloat = context.currentFloatPence() / 2L;
        return Optional.of(new PrizeAward(PrizeType.FULL_HOUSE, halfFloat, true));
    }
}
