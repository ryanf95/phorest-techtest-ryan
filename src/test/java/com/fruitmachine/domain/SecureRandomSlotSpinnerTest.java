package com.fruitmachine.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecureRandomSlotSpinnerTest {

    private final SecureRandomSlotSpinner spinner = new SecureRandomSlotSpinner();

    @Test
    void returnsRequestedNumberOfSlotsFromAvailableColours() {
        List<Colour> available = Colour.DEFAULT_COLOURS;

        List<Colour> result = spinner.spin(4, available);

        assertThat(result).hasSize(4);
        assertThat(result).allMatch(available::contains);
    }

    @Test
    void rejectsNonPositiveSlotCount() {
        assertThatThrownBy(() -> spinner.spin(0, Colour.DEFAULT_COLOURS))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsEmptyColourPalette() {
        assertThatThrownBy(() -> spinner.spin(4, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
