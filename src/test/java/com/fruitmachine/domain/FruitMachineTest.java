package com.fruitmachine.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FruitMachineTest {

    @ParameterizedTest
    @MethodSource("jackpotSpins")
    void detectsJackpotWhenAllFourSlotsMatch(List<Colour> spunSlots) {
        SlotSpinner fixedSpinner = (slotCount, colours) -> spunSlots;
        FruitMachine machine = new FruitMachine(fixedSpinner);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.slots()).containsExactlyElementsOf(spunSlots);
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.JACKPOT);
        assertThat(outcome.isJackpot()).isTrue();
    }

    static Stream<List<Colour>> jackpotSpins() {
        return Stream.of(
                List.of(Colour.BLACK, Colour.BLACK, Colour.BLACK, Colour.BLACK),
                List.of(Colour.WHITE, Colour.WHITE, Colour.WHITE, Colour.WHITE),
                List.of(Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.GREEN),
                List.of(Colour.YELLOW, Colour.YELLOW, Colour.YELLOW, Colour.YELLOW)
        );
    }

    @ParameterizedTest
    @MethodSource("nonJackpotSpins")
    void returnsNoPrizeWhenSlotsDoNotAllMatch(List<Colour> spunSlots) {
        SlotSpinner fixedSpinner = (slotCount, colours) -> spunSlots;
        FruitMachine machine = new FruitMachine(fixedSpinner);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.slots()).containsExactlyElementsOf(spunSlots);
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.NONE);
        assertThat(outcome.isJackpot()).isFalse();
    }

    static Stream<List<Colour>> nonJackpotSpins() {
        return Stream.of(
                List.of(Colour.BLACK, Colour.BLACK, Colour.BLACK, Colour.WHITE),
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.YELLOW),
                List.of(Colour.GREEN, Colour.GREEN, Colour.YELLOW, Colour.YELLOW),
                List.of(Colour.WHITE, Colour.BLACK, Colour.WHITE, Colour.BLACK)
        );
    }

    @Test
    void defaultMachineSpinsFourSlotsFromDefaultFourColours() {
        FruitMachine machine = new FruitMachine();

        SpinOutcome outcome = machine.play();

        assertThat(outcome.slots()).hasSize(4);
        assertThat(outcome.slots()).allMatch(Colour.DEFAULT_COLOURS::contains);
    }

    @Test
    void rejectsSpinnerReturningUnexpectedSlotCount() {
        SlotSpinner brokenSpinner = (slotCount, colours) -> List.of(Colour.BLACK, Colour.BLACK);
        FruitMachine machine = new FruitMachine(brokenSpinner);

        assertThatThrownBy(machine::play)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Expected 4 slots");
    }
}
