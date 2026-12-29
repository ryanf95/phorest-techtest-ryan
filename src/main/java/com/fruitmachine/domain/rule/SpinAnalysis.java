package com.fruitmachine.domain.rule;

import com.fruitmachine.domain.Colour;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Single-pass O(N) summary of a spin's slot colours, reused by all {@link PrizeRule}s
 * so adding rules never re-scans the slot list.
 */
public record SpinAnalysis(
        int slotCount,
        boolean allSame,
        boolean allDistinct,
        int maxAdjacentRun
) {

    public static SpinAnalysis analyse(List<Colour> slots) {
        return analyse(slots, Integer.MAX_VALUE);
    }

    /**
     * Analyses slots in O(N) time. When {@code slots.size() > paletteSize}, the
     * Pigeonhole Principle guarantees colours cannot all be distinct, avoiding
     * {@link HashSet} allocation altogether (O(1) auxiliary space).
     */
    public static SpinAnalysis analyse(List<Colour> slots, int paletteSize) {
        if (slots == null || slots.isEmpty()) {
            throw new IllegalArgumentException("slots must not be null or empty");
        }
        if (paletteSize < 1) {
            throw new IllegalArgumentException("paletteSize must be at least 1");
        }

        int size = slots.size();
        Colour first = slots.get(0);
        if (first == null) {
            throw new IllegalArgumentException("slots must not contain null entries");
        }
        Colour previous = first;

        boolean allSame = true;
        boolean allDistinct = size <= paletteSize;
        int currentRun = 1;
        int maxRun = 1;

        Set<Colour> seen = null;
        if (allDistinct) {
            seen = new HashSet<>(Math.min(size, paletteSize));
            seen.add(first);
        }

        for (int i = 1; i < size; i++) {
            Colour current = slots.get(i);
            if (current == null) {
                throw new IllegalArgumentException("slots must not contain null entries");
            }
            if (!current.equals(first)) {
                allSame = false;
            }
            if (current.equals(previous)) {
                currentRun++;
                if (currentRun > maxRun) {
                    maxRun = currentRun;
                }
            } else {
                currentRun = 1;
            }
            if (allDistinct && !seen.add(current)) {
                allDistinct = false;
                seen = null; // allow early GC once a duplicate is found
            }
            previous = current;
        }

        return new SpinAnalysis(size, allSame, allDistinct, maxRun);
    }
}
