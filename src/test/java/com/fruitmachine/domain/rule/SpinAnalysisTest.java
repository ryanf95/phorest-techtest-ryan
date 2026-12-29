package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.Colour;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpinAnalysisTest {

    @Test
    void detectsAllSameAndMaxRunOnJackpot() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.GREEN, Colour.GREEN, Colour.GREEN, Colour.GREEN));

        assertThat(analysis.slotCount()).isEqualTo(4);
        assertThat(analysis.allSame()).isTrue();
        assertThat(analysis.allDistinct()).isFalse();
        assertThat(analysis.maxAdjacentRun()).isEqualTo(4);
    }

    @Test
    void detectsAllDistinctOnFullHouse() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.YELLOW));

        assertThat(analysis.allSame()).isFalse();
        assertThat(analysis.allDistinct()).isTrue();
        assertThat(analysis.maxAdjacentRun()).isEqualTo(1);
    }

    @Test
    void detectsNonAdjacentDuplicateAsNeitherFullHouseNorAdjacentMatch() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK));

        assertThat(analysis.allSame()).isFalse();
        assertThat(analysis.allDistinct()).isFalse();
        assertThat(analysis.maxAdjacentRun()).isEqualTo(1);
    }

    @Test
    void tracksLongestAdjacentRunAcrossMultipleRuns() {
        SpinAnalysis analysis = SpinAnalysis.analyse(
                List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.WHITE, Colour.WHITE, Colour.GREEN));

        assertThat(analysis.allSame()).isFalse();
        assertThat(analysis.allDistinct()).isFalse();
        assertThat(analysis.maxAdjacentRun()).isEqualTo(3);
    }

    @Test
    void rejectsNullOrEmptySlots() {
        assertThatThrownBy(() -> SpinAnalysis.analyse(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SpinAnalysis.analyse(List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        java.util.List<Colour> withNull = new java.util.ArrayList<>();
        withNull.add(Colour.BLACK);
        withNull.add(null);
        assertThatThrownBy(() -> SpinAnalysis.analyse(withNull))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("null");
    }

    @Test
    void skipsDistinctTrackingWhenSlotsExceedPaletteSizeByPigeonholePrinciple() {
        List<Colour> slots = List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK, Colour.WHITE);

        SpinAnalysis analysis = SpinAnalysis.analyse(slots, 3);

        assertThat(analysis.slotCount()).isEqualTo(5);
        assertThat(analysis.allSame()).isFalse();
        assertThat(analysis.allDistinct()).isFalse();
        assertThat(analysis.maxAdjacentRun()).isEqualTo(1);
    }
}
