package com.fruitmachine.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ColourTest {

    @Test
    void normalisesWhitespaceAndCase() {
        Colour colour = new Colour("  Green  ");

        assertThat(colour.value()).isEqualTo("green");
        assertThat(colour).isEqualTo(Colour.GREEN);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsNullOrBlankColour(String invalidValue) {
        assertThatThrownBy(() -> new Colour(invalidValue))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void rejectsExcessivelyLongColourName() {
        String tooLong = "a".repeat(Colour.MAX_LENGTH + 1);

        assertThatThrownBy(() -> new Colour(tooLong))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("length");
    }

    @Test
    void exposesFourDefaultColours() {
        assertThat(Colour.DEFAULT_COLOURS)
                .containsExactly(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.YELLOW);
    }
}
