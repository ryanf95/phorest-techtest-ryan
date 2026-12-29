package com.fruitmachine.persistence;

import com.fruitmachine.domain.Colour;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ColourListConverterTest {

    private final ColourListConverter converter = new ColourListConverter();

    @Test
    void roundTripsDefaultColoursAsJsonArray() {
        String json = converter.convertToDatabaseColumn(Colour.DEFAULT_COLOURS);

        assertThat(json).isEqualTo("[\"black\",\"white\",\"green\",\"yellow\"]");
        assertThat(converter.convertToEntityAttribute(json))
                .containsExactlyElementsOf(Colour.DEFAULT_COLOURS);
    }

    @Test
    void roundTripsFiveHundredColoursCleanly() {
        List<Colour> palette = IntStream.range(0, 500)
                .mapToObj(i -> new Colour("colour-" + i))
                .toList();

        String json = converter.convertToDatabaseColumn(palette);
        List<Colour> restored = converter.convertToEntityAttribute(json);

        assertThat(restored).containsExactlyElementsOf(palette);
    }

    @Test
    void escapesQuotesAndBackslashesSafely() {
        List<Colour> special = List.of(new Colour("dark \"red\""), new Colour("sky\\blue"));

        String json = converter.convertToDatabaseColumn(special);
        List<Colour> restored = converter.convertToEntityAttribute(json);

        assertThat(restored).containsExactlyElementsOf(special);
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> converter.convertToEntityAttribute("not-json"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> converter.convertToEntityAttribute("[\"black\",]"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Trailing comma");
    }
}
