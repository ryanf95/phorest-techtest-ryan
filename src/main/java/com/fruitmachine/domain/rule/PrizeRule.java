package com.fruitmachine.domain.rule;

import java.util.Optional;

/**
 * Extensible prize rule evaluated in priority order by {@link PrizeEvaluator}.
 */
@FunctionalInterface
public interface PrizeRule {

    Optional<PrizeAward> evaluate(PrizeEvaluationContext context);
}
