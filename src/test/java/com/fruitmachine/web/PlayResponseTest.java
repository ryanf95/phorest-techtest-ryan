package com.fruitmachine.web;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.PrizeType;
import com.fruitmachine.domain.SpinOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class PlayResponseTest {

    @Test
    void includesSlotsByDefaultWhenAtOrBelowThreshold() {
        SpinOutcome outcome = new SpinOutcome(
                Colour.DEFAULT_COLOURS, PrizeType.FULL_HOUSE, 500L, 0L, 0L, false, 500L, 0L);

        PlayResponse response = PlayResponse.from("default", outcome, null);

        assertThat(response.slotCount()).isEqualTo(4);
        assertThat(response.slotsIncluded()).isTrue();
        assertThat(response.slots()).containsExactly("black", "white", "green", "yellow");
    }

    @Test
    void omitsSlotsByDefaultWhenAboveThresholdToPreventHugeJsonPayloads() {
        List<Colour> manySlots = IntStream.range(0, PlayResponse.DEFAULT_MAX_INLINE_SLOTS + 1)
                .mapToObj(i -> i % 2 == 0 ? Colour.BLACK : Colour.WHITE)
                .toList();
        SpinOutcome outcome = new SpinOutcome(
                manySlots, PrizeType.NONE, 0L, 0L, 0L, false, 1_100L, 0L);

        PlayResponse response = PlayResponse.from("large", outcome, null);

        assertThat(response.slotCount()).isEqualTo(PlayResponse.DEFAULT_MAX_INLINE_SLOTS + 1);
        assertThat(response.slotsIncluded()).isFalse();
        assertThat(response.slots()).isNull();
    }

    @Test
    void honoursExplicitIncludeSlotsOverrideInBothDirections() {
        SpinOutcome small = new SpinOutcome(
                Colour.DEFAULT_COLOURS, PrizeType.FULL_HOUSE, 500L, 0L, 0L, false, 500L, 0L);
        PlayResponse omittedSmall = PlayResponse.from("default", small, false);
        assertThat(omittedSmall.slotsIncluded()).isFalse();
        assertThat(omittedSmall.slots()).isNull();

        List<Colour> manySlots = IntStream.range(0, PlayResponse.DEFAULT_MAX_INLINE_SLOTS + 5)
                .mapToObj(i -> Colour.GREEN)
                .toList();
        SpinOutcome large = new SpinOutcome(
                manySlots, PrizeType.JACKPOT, 1_100L, 0L, 0L, false, 0L, 0L);
        PlayResponse includedLarge = PlayResponse.from("large", large, true);
        assertThat(includedLarge.slotsIncluded()).isTrue();
        assertThat(includedLarge.slots()).hasSize(PlayResponse.DEFAULT_MAX_INLINE_SLOTS + 5);
    }
}
