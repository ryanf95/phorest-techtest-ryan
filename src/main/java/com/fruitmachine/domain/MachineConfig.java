package com.fruitmachine.domain;

import com.fruitmachine.domain.rule.AdjacentMatchRule;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable configuration for a fruit machine, enforcing domain invariants
 * and OWASP API4 resource-exhaustion bounds at construction time.
 */
public record MachineConfig(
        int slotCount,
        List<Colour> colours,
        int smallPrizeAdjacentCount,
        long playCostPence
) {

    public static final int MIN_SLOT_COUNT = 2;
    public static final int MAX_SLOT_COUNT = 100_000;
    public static final int MIN_COLOUR_COUNT = 2;
    public static final int MAX_COLOUR_COUNT = 10_000;
    public static final int MIN_SMALL_PRIZE_ADJACENT_COUNT = 2;

    public static final int DEFAULT_SLOT_COUNT = 4;
    public static final int DEFAULT_SMALL_PRIZE_ADJACENT_COUNT = 2;
    public static final long DEFAULT_PLAY_COST_PENCE = 100L;
    public static final long MAX_PLAY_COST_PENCE = Long.MAX_VALUE / AdjacentMatchRule.PAYOUT_MULTIPLIER;

    public MachineConfig {
        if (slotCount < MIN_SLOT_COUNT || slotCount > MAX_SLOT_COUNT) {
            throw new IllegalArgumentException(
                    "slotCount must be between " + MIN_SLOT_COUNT + " and " + MAX_SLOT_COUNT);
        }
        if (colours == null || colours.size() < MIN_COLOUR_COUNT || colours.size() > MAX_COLOUR_COUNT) {
            throw new IllegalArgumentException(
                    "colours must contain between " + MIN_COLOUR_COUNT + " and " + MAX_COLOUR_COUNT + " entries");
        }
        Set<Colour> seen = new HashSet<>(colours.size());
        for (Colour colour : colours) {
            if (colour == null) {
                throw new IllegalArgumentException("colours must not contain null entries");
            }
            if (!seen.add(colour)) {
                throw new IllegalArgumentException("colours must not contain duplicates: " + colour.value());
            }
        }
        if (smallPrizeAdjacentCount < MIN_SMALL_PRIZE_ADJACENT_COUNT
                || smallPrizeAdjacentCount > slotCount) {
            throw new IllegalArgumentException(
                    "smallPrizeAdjacentCount must be between "
                            + MIN_SMALL_PRIZE_ADJACENT_COUNT + " and slotCount (" + slotCount + ")");
        }
        if (playCostPence <= 0 || playCostPence > MAX_PLAY_COST_PENCE) {
            throw new IllegalArgumentException(
                    "playCost must be positive and at most " + MAX_PLAY_COST_PENCE);
        }
        colours = List.copyOf(colours);
    }

    public static MachineConfig defaultConfig() {
        return new MachineConfig(
                DEFAULT_SLOT_COUNT,
                Colour.DEFAULT_COLOURS,
                DEFAULT_SMALL_PRIZE_ADJACENT_COUNT,
                DEFAULT_PLAY_COST_PENCE
        );
    }

    /**
     * By the Pigeonhole Principle, all slots can only show distinct colours
     * when the palette has at least as many colours as there are slots.
     */
    public boolean isFullHousePossible() {
        return colours.size() >= slotCount;
    }
}
