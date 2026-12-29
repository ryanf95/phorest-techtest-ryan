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
    void jackpotPaysOutEntireFloatIncludingCurrentPlayCost(List<Colour> spunSlots) {
        FruitMachine machine = new FruitMachine(1_000L, 100L, (count, colours) -> spunSlots);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.slots()).containsExactlyElementsOf(spunSlots);
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.JACKPOT);
        assertThat(outcome.isJackpot()).isTrue();
        assertThat(outcome.payoutPence()).isEqualTo(1_100L);
        assertThat(outcome.shortfallPence()).isZero();
        assertThat(outcome.freePlaysCredited()).isZero();
        assertThat(outcome.freePlayUsed()).isFalse();
        assertThat(outcome.remainingFloatPence()).isZero();
        assertThat(machine.getFloatPence()).isZero();
    }

    static Stream<List<Colour>> jackpotSpins() {
        return Stream.of(
                List.of(Colour.BLACK, Colour.BLACK, Colour.BLACK, Colour.BLACK),
                List.of(Colour.WHITE, Colour.WHITE, Colour.WHITE, Colour.WHITE),
                List.of(Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.GREEN),
                List.of(Colour.YELLOW, Colour.YELLOW, Colour.YELLOW, Colour.YELLOW)
        );
    }

    @Test
    void fullHousePaysOutHalfOfUpdatedFloatWithFloorDivision() {
        List<Colour> fullHouse = List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.YELLOW);
        FruitMachine machine = new FruitMachine(105L, 100L, (count, colours) -> fullHouse);

        SpinOutcome outcome = machine.play();

        // Updated float = 105 + 100 = 205 -> half (floor) = 102, remaining = 103
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.FULL_HOUSE);
        assertThat(outcome.payoutPence()).isEqualTo(102L);
        assertThat(outcome.shortfallPence()).isZero();
        assertThat(outcome.freePlaysCredited()).isZero();
        assertThat(outcome.remainingFloatPence()).isEqualTo(103L);
        assertThat(machine.getFloatPence()).isEqualTo(103L);
    }

    @ParameterizedTest
    @MethodSource("smallPrizeSpins")
    void smallPrizePaysFiveTimesPlayCostWhenFloatCoversIt(List<Colour> spunSlots) {
        FruitMachine machine = new FruitMachine(1_000L, 100L, (count, colours) -> spunSlots);

        SpinOutcome outcome = machine.play();

        // Updated float = 1100, prize = 500 -> remaining = 600
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.SMALL_PRIZE);
        assertThat(outcome.payoutPence()).isEqualTo(500L);
        assertThat(outcome.shortfallPence()).isZero();
        assertThat(outcome.freePlaysCredited()).isZero();
        assertThat(outcome.remainingFloatPence()).isEqualTo(600L);
        assertThat(machine.getFloatPence()).isEqualTo(600L);
    }

    static Stream<List<Colour>> smallPrizeSpins() {
        return Stream.of(
                List.of(Colour.BLACK, Colour.BLACK, Colour.GREEN, Colour.YELLOW),
                List.of(Colour.BLACK, Colour.WHITE, Colour.WHITE, Colour.YELLOW),
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.GREEN),
                List.of(Colour.BLACK, Colour.BLACK, Colour.BLACK, Colour.WHITE),
                List.of(Colour.GREEN, Colour.GREEN, Colour.YELLOW, Colour.YELLOW)
        );
    }

    @Test
    void losingSpinRetainsPlayCostInFloat() {
        List<Colour> losingSpin = List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK);
        FruitMachine machine = new FruitMachine(500L, 100L, (count, colours) -> losingSpin);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.prizeType()).isEqualTo(PrizeType.NONE);
        assertThat(outcome.isJackpot()).isFalse();
        assertThat(outcome.payoutPence()).isZero();
        assertThat(outcome.shortfallPence()).isZero();
        assertThat(outcome.freePlaysCredited()).isZero();
        assertThat(outcome.remainingFloatPence()).isEqualTo(600L);
        assertThat(machine.getFloatPence()).isEqualTo(600L);
    }

    @Test
    void smallPrizeShortfallPaysAvailableFloatAndCreditsExactFreePlays() {
        List<Colour> smallPrize = List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN);
        // Starting 100 + playCost 100 = 200 float; prize = 500 -> pays 200, shortfall = 300 -> 3 free plays
        FruitMachine machine = new FruitMachine(100L, 100L, (count, colours) -> smallPrize);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.prizeType()).isEqualTo(PrizeType.SMALL_PRIZE);
        assertThat(outcome.payoutPence()).isEqualTo(200L);
        assertThat(outcome.shortfallPence()).isEqualTo(300L);
        assertThat(outcome.freePlaysCredited()).isEqualTo(3L);
        assertThat(outcome.remainingFloatPence()).isZero();
        assertThat(outcome.freePlaysRemaining()).isEqualTo(3L);
        assertThat(machine.getFreePlaysAvailable()).isEqualTo(3L);
    }

    @Test
    void smallPrizeShortfallRoundsUpFreePlaysWithCeilingDivision() {
        List<Colour> smallPrize = List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN);
        // Starting 150 + playCost 100 = 250 float; prize = 500 -> pays 250, shortfall = 250 -> ceil(250/100) = 3
        FruitMachine machine = new FruitMachine(150L, 100L, (count, colours) -> smallPrize);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.payoutPence()).isEqualTo(250L);
        assertThat(outcome.shortfallPence()).isEqualTo(250L);
        assertThat(outcome.freePlaysCredited()).isEqualTo(3L);
        assertThat(outcome.remainingFloatPence()).isZero();
        assertThat(outcome.freePlaysRemaining()).isEqualTo(3L);
    }

    @Test
    void subsequentSpinAutomaticallyRedeemsFreePlayWithoutGrowingFloat() {
        List<Colour> smallPrize = List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN);
        List<Colour> losingSpin = List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK);
        List<List<Colour>> sequence = List.of(smallPrize, losingSpin);
        int[] index = {0};
        FruitMachine machine = new FruitMachine(100L, 100L, (count, colours) -> sequence.get(index[0]++));

        SpinOutcome first = machine.play();
        assertThat(first.freePlaysRemaining()).isEqualTo(3L);
        assertThat(first.remainingFloatPence()).isZero();

        SpinOutcome second = machine.play();
        assertThat(second.freePlayUsed()).isTrue();
        assertThat(second.prizeType()).isEqualTo(PrizeType.NONE);
        assertThat(second.remainingFloatPence()).isZero();
        assertThat(second.freePlaysRemaining()).isEqualTo(2L);
    }

    @Test
    void freePlayWinningSmallPrizeWithEmptyFloatCreditsFiveMoreFreePlays() {
        List<Colour> smallPrize = List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN);
        FruitMachine machine = new FruitMachine(0L, 100L, 2L, (count, colours) -> smallPrize);

        SpinOutcome outcome = machine.play();

        // Consumes 1 free play (2 -> 1), float stays 0, wins 500 -> shortfall 500 -> +5 free plays (1 -> 6)
        assertThat(outcome.freePlayUsed()).isTrue();
        assertThat(outcome.payoutPence()).isZero();
        assertThat(outcome.shortfallPence()).isEqualTo(500L);
        assertThat(outcome.freePlaysCredited()).isEqualTo(5L);
        assertThat(outcome.freePlaysRemaining()).isEqualTo(6L);
    }

    @Test
    void jackpotOnZeroFloatFreePlayDoesNotCreditShortfallFreePlays() {
        List<Colour> jackpot = List.of(Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.GREEN);
        FruitMachine machine = new FruitMachine(0L, 100L, 1L, (count, colours) -> jackpot);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.prizeType()).isEqualTo(PrizeType.JACKPOT);
        assertThat(outcome.freePlayUsed()).isTrue();
        assertThat(outcome.payoutPence()).isZero();
        assertThat(outcome.shortfallPence()).isZero();
        assertThat(outcome.freePlaysCredited()).isZero();
        assertThat(outcome.freePlaysRemaining()).isZero();
    }

    @Test
    void defaultMachineSpinsFourSlotsFromDefaultFourColours() {
        FruitMachine machine = new FruitMachine();

        SpinOutcome outcome = machine.play();

        assertThat(outcome.slots()).hasSize(4);
        assertThat(outcome.slots()).allMatch(Colour.DEFAULT_COLOURS::contains);
    }

    @Test
    void rejectsInvalidFloatPlayCostAndFreePlays() {
        SlotSpinner noop = (count, colours) -> Colour.DEFAULT_COLOURS;

        assertThatThrownBy(() -> new FruitMachine(-1L, 100L, noop))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("float");
        assertThatThrownBy(() -> new FruitMachine(100L, 0L, noop))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("playCost");
        assertThatThrownBy(() -> new FruitMachine(100L, -50L, noop))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("playCost");
        assertThatThrownBy(() -> new FruitMachine(100L, 100L, -1L, noop))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("freePlays");
        assertThatThrownBy(() -> new FruitMachine(100L, Long.MAX_VALUE / 2, noop))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("playCost");
    }

    @Test
    void rejectsSpinnerReturningUnexpectedSlotCount() {
        SlotSpinner brokenSpinner = (slotCount, colours) -> List.of(Colour.BLACK, Colour.BLACK);
        FruitMachine machine = new FruitMachine(1_000L, 100L, brokenSpinner);

        assertThatThrownBy(machine::play)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Expected 4 slots");
    }

    @Test
    void configurableAdjacentThresholdKRequiresKAdjacentSlotsForSmallPrize() {
        MachineConfig config = new MachineConfig(6, Colour.DEFAULT_COLOURS, 3, 100L);

        // Only 2 adjacent matching -> NONE when k = 3
        List<Colour> pairOnly = List.of(
                Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.YELLOW, Colour.WHITE);
        FruitMachine machinePair = new FruitMachine(config, 1_000L, (count, colours) -> pairOnly);
        assertThat(machinePair.play().prizeType()).isEqualTo(PrizeType.NONE);

        // 3 adjacent matching -> SMALL_PRIZE when k = 3
        List<Colour> triple = List.of(
                Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.YELLOW);
        FruitMachine machineTriple = new FruitMachine(config, 1_000L, (count, colours) -> triple);
        SpinOutcome outcome = machineTriple.play();
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.SMALL_PRIZE);
        assertThat(outcome.payoutPence()).isEqualTo(500L);
    }

    @Test
    void jackpotStillBeatsSmallPrizeWhenKEqualsSlotCount() {
        MachineConfig config = new MachineConfig(5, Colour.DEFAULT_COLOURS, 5, 100L);
        List<Colour> allSame = List.of(
                Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.GREEN);
        FruitMachine machine = new FruitMachine(config, 2_000L, (count, colours) -> allSame);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.prizeType()).isEqualTo(PrizeType.JACKPOT);
        assertThat(outcome.payoutPence()).isEqualTo(2_100L);
        assertThat(outcome.remainingFloatPence()).isZero();
    }

    @Test
    void supportsHundredsOfColoursAndFullHouseAcrossManySlots() {
        List<Colour> palette = java.util.stream.IntStream.range(0, 500)
                .mapToObj(i -> new Colour("colour-" + i))
                .toList();
        MachineConfig config = new MachineConfig(10, palette, 3, 200L);
        List<Colour> tenDistinct = palette.subList(0, 10);
        FruitMachine machine = new FruitMachine(config, 1_000L, (count, colours) -> tenDistinct);

        SpinOutcome outcome = machine.play();

        // Updated float = 1000 + 200 = 1200 -> full house = 600
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.FULL_HOUSE);
        assertThat(outcome.payoutPence()).isEqualTo(600L);
        assertThat(outcome.remainingFloatPence()).isEqualTo(600L);
    }

    @Test
    void handlesLargeSlotCountEfficientlyInLinearTime() {
        int slotCount = 50_000;
        List<Colour> palette = java.util.stream.IntStream.range(0, 500)
                .mapToObj(i -> new Colour("c-" + i))
                .toList();
        MachineConfig config = new MachineConfig(slotCount, palette, 4, 100L);

        // Alternating colours with a 4-adjacent run placed at the very end
        List<Colour> largeSpin = new java.util.ArrayList<>(slotCount);
        for (int i = 0; i < slotCount - 4; i++) {
            largeSpin.add(palette.get(i % palette.size()));
        }
        Colour runColour = palette.get(499);
        for (int i = 0; i < 4; i++) {
            largeSpin.add(runColour);
        }

        FruitMachine machine = new FruitMachine(config, 5_000L, (count, colours) -> largeSpin);

        SpinOutcome outcome = machine.play();

        assertThat(outcome.slots()).hasSize(slotCount);
        assertThat(outcome.prizeType()).isEqualTo(PrizeType.SMALL_PRIZE);
        assertThat(outcome.payoutPence()).isEqualTo(500L);
        assertThat(outcome.remainingFloatPence()).isEqualTo(4_600L);
    }
}
