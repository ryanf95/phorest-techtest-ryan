package com.fruitmachine.domain;

import java.util.List;
import java.util.Objects;

/**
 * Core fruit machine domain model (Part 1: 4 slots, 4 colours, jackpot detection).
 */
public class FruitMachine {

    public static final int DEFAULT_SLOT_COUNT = 4;

    private final int slotCount;
    private final List<Colour> colours;
    private final SlotSpinner spinner;

    public FruitMachine() {
        this(new SecureRandomSlotSpinner());
    }

    public FruitMachine(SlotSpinner spinner) {
        this.slotCount = DEFAULT_SLOT_COUNT;
        this.colours = Colour.DEFAULT_COLOURS;
        this.spinner = Objects.requireNonNull(spinner, "spinner must not be null");
    }

    public SpinOutcome play() {
        List<Colour> spunSlots = spinner.spin(slotCount, colours);
        if (spunSlots == null || spunSlots.size() != slotCount) {
            int actual = spunSlots == null ? 0 : spunSlots.size();
            throw new IllegalStateException(
                    "Expected " + slotCount + " slots from spinner, but got " + actual);
        }

        PrizeType prizeType = isAllSameColour(spunSlots) ? PrizeType.JACKPOT : PrizeType.NONE;
        return new SpinOutcome(spunSlots, prizeType);
    }

    private static boolean isAllSameColour(List<Colour> slots) {
        Colour first = slots.get(0);
        for (int i = 1; i < slots.size(); i++) {
            if (!first.equals(slots.get(i))) {
                return false;
            }
        }
        return true;
    }
}
