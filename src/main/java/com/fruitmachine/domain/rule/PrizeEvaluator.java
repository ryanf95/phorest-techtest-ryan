package com.fruitmachine.domain.rule;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Evaluates an ordered list of {@link PrizeRule}s and returns the highest-priority match.
 */
public final class PrizeEvaluator {

    private final List<PrizeRule> rules;

    public PrizeEvaluator(List<PrizeRule> rules) {
        Objects.requireNonNull(rules, "rules must not be null");
        this.rules = List.copyOf(rules);
    }

    public static PrizeEvaluator defaultEvaluator() {
        return new PrizeEvaluator(List.of(
                new JackpotRule(),
                new FullHouseRule(),
                new AdjacentMatchRule()
        ));
    }

    public PrizeAward evaluate(PrizeEvaluationContext context) {
        Objects.requireNonNull(context, "context must not be null");
        for (PrizeRule rule : rules) {
            Optional<PrizeAward> match = rule.evaluate(context);
            if (match.isPresent()) {
                return match.get();
            }
        }
        return PrizeAward.NONE;
    }
}
