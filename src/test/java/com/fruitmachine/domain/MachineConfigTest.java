package com.fruitmachine.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MachineConfigTest {

    @Test
    void defaultConfigMatchesPartOneAndTwoSpecification() {
        MachineConfig config = MachineConfig.defaultConfig();

        assertThat(config.slotCount()).isEqualTo(4);
        assertThat(config.colours()).containsExactlyElementsOf(Colour.DEFAULT_COLOURS);
        assertThat(config.smallPrizeAdjacentCount()).isEqualTo(2);
        assertThat(config.playCostPence()).isEqualTo(100L);
        assertThat(config.isFullHousePossible()).isTrue();
    }

    @Test
    void acceptsHundredsOfColoursAndVariableSlotsAndK() {
        List<Colour> fiveHundredColours = IntStream.range(0, 500)
                .mapToObj(i -> new Colour("colour-" + i))
                .toList();

        MachineConfig config = new MachineConfig(20, fiveHundredColours, 4, 250L);

        assertThat(config.slotCount()).isEqualTo(20);
        assertThat(config.colours()).hasSize(500);
        assertThat(config.smallPrizeAdjacentCount()).isEqualTo(4);
        assertThat(config.playCostPence()).isEqualTo(250L);
        assertThat(config.isFullHousePossible()).isTrue();
    }

    @Test
    void identifiesWhenFullHouseIsImpossibleByPigeonholePrinciple() {
        MachineConfig config = new MachineConfig(5, List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN), 2, 100L);

        assertThat(config.isFullHousePossible()).isFalse();
    }

    @Test
    void rejectsDuplicateColoursCaseInsensitively() {
        List<Colour> withDuplicates = List.of(new Colour("Red"), new Colour("  red  "), new Colour("blue"));

        assertThatThrownBy(() -> new MachineConfig(4, withDuplicates, 2, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicate");
    }

    @Test
    void rejectsNullElementInColourList() {
        List<Colour> withNull = new ArrayList<>();
        withNull.add(Colour.BLACK);
        withNull.add(null);

        assertThatThrownBy(() -> new MachineConfig(4, withNull, 2, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("null");
    }

    @Test
    void rejectsSlotCountOutsideAllowedBounds() {
        assertThatThrownBy(() -> new MachineConfig(1, Colour.DEFAULT_COLOURS, 2, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("slotCount");
        assertThatThrownBy(() -> new MachineConfig(
                MachineConfig.MAX_SLOT_COUNT + 1, Colour.DEFAULT_COLOURS, 2, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("slotCount");
    }

    @Test
    void rejectsColourCountOutsideAllowedBounds() {
        assertThatThrownBy(() -> new MachineConfig(4, List.of(Colour.BLACK), 2, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("colours");

        List<Colour> tooManyColours = IntStream.range(0, MachineConfig.MAX_COLOUR_COUNT + 1)
                .mapToObj(i -> new Colour("c-" + i))
                .toList();
        assertThatThrownBy(() -> new MachineConfig(4, tooManyColours, 2, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("colours");
    }

    @Test
    void rejectsSmallPrizeAdjacentCountOutsideValidRange() {
        assertThatThrownBy(() -> new MachineConfig(4, Colour.DEFAULT_COLOURS, 1, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("smallPrizeAdjacentCount");
        assertThatThrownBy(() -> new MachineConfig(4, Colour.DEFAULT_COLOURS, 5, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("smallPrizeAdjacentCount");
    }

    @Test
    void rejectsInvalidOrOverflowingPlayCost() {
        assertThatThrownBy(() -> new MachineConfig(4, Colour.DEFAULT_COLOURS, 2, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("playCost");
        assertThatThrownBy(() -> new MachineConfig(4, Colour.DEFAULT_COLOURS, 2, Long.MAX_VALUE / 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("playCost");
    }
}
