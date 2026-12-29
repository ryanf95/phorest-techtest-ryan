package com.fruitmachine.domain;

import java.util.List;
import java.util.Locale;

/**
 * Immutable, normalised colour value object.
 * Using a value object rather than a fixed enum keeps Part 1 type-safe while
 * allowing arbitrary colour palettes in Part 3 without breaking the domain model.
 */
public record Colour(String value) {

    public static final int MAX_LENGTH = 64;

    public static final Colour BLACK = new Colour("black");
    public static final Colour WHITE = new Colour("white");
    public static final Colour GREEN = new Colour("green");
    public static final Colour YELLOW = new Colour("yellow");

    public static final List<Colour> DEFAULT_COLOURS = List.of(BLACK, WHITE, GREEN, YELLOW);

    public Colour {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Colour must not be null or blank");
        }
        String normalised = value.trim().toLowerCase(Locale.ROOT);
        if (normalised.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "Colour length must not exceed " + MAX_LENGTH + " characters");
        }
        value = normalised;
    }
}
