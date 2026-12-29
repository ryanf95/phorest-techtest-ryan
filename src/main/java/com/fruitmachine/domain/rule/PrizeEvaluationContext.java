package com.fruitmachine.domain.rule;

import java.util.Objects;

public record PrizeEvaluationContext(
        SpinAnalysis analysis,
        long currentFloatPence,
        long playCostPence,
        int smallPrizeAdjacentCount
) {
    public PrizeEvaluationContext {
        Objects.requireNonNull(analysis, "analysis must not be null");
        if (currentFloatPence < 0) {
            throw new IllegalArgumentException("currentFloatPence must not be negative");
        }
        if (playCostPence <= 0) {
            throw new IllegalArgumentException("playCostPence must be positive");
        }
        if (smallPrizeAdjacentCount < 2) {
            throw new IllegalArgumentException("smallPrizeAdjacentCount must be at least 2");
        }
    }
}
