package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.PrizeType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PrizeEvaluatorTest {

    private final PrizeEvaluator evaluator = PrizeEvaluator.defaultEvaluator();

    @Test
    void jackpotTakesPrecedenceOverAdjacentMatch() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.YELLOW, Colour.YELLOW, Colour.YELLOW, Colour.YELLOW));
        PrizeEvaluationContext ctx = new PrizeEvaluationContext(analysis, 1_000L, 100L, 2);

        PrizeAward award = evaluator.evaluate(ctx);

        assertThat(award.prizeType()).isEqualTo(PrizeType.JACKPOT);
        assertThat(award.rawPrizePence()).isEqualTo(1_000L);
        assertThat(award.eligibleForShortfallFreePlays()).isFalse();
    }

    @Test
    void fullHousePaysHalfTheFloatWithFloorDivision() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.YELLOW));
        PrizeEvaluationContext ctx = new PrizeEvaluationContext(analysis, 205L, 100L, 2);

        PrizeAward award = evaluator.evaluate(ctx);

        assertThat(award.prizeType()).isEqualTo(PrizeType.FULL_HOUSE);
        assertThat(award.rawPrizePence()).isEqualTo(102L);
        assertThat(award.eligibleForShortfallFreePlays()).isTrue();
    }

    @Test
    void smallPrizePaysFiveTimesPlayCostForTwoOrMoreAdjacentMatches() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.GREEN, Colour.GREEN, Colour.YELLOW));
        PrizeEvaluationContext ctx = new PrizeEvaluationContext(analysis, 1_000L, 150L, 2);

        PrizeAward award = evaluator.evaluate(ctx);

        assertThat(award.prizeType()).isEqualTo(PrizeType.SMALL_PRIZE);
        assertThat(award.rawPrizePence()).isEqualTo(750L);
        assertThat(award.eligibleForShortfallFreePlays()).isTrue();
    }

    @Test
    void returnsNoPrizeWhenNoRuleMatches() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK));
        PrizeEvaluationContext ctx = new PrizeEvaluationContext(analysis, 1_000L, 100L, 2);

        PrizeAward award = evaluator.evaluate(ctx);

        assertThat(award.prizeType()).isEqualTo(PrizeType.NONE);
        assertThat(award.rawPrizePence()).isZero();
    }

    @Test
    void supportsAddingCustomRuleWithoutModifyingEvaluator() {
        PrizeRule customBonusRule = ctx -> java.util.Optional.of(
                new PrizeAward(PrizeType.SMALL_PRIZE, 999L, true));
        PrizeEvaluator customEvaluator = new PrizeEvaluator(List.of(customBonusRule));
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK));

        PrizeAward award = customEvaluator.evaluate(
                new PrizeEvaluationContext(analysis, 1_000L, 100L, 2));

        assertThat(award.rawPrizePence()).isEqualTo(999L);
    }
}
