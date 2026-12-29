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
        if (slots == null || slots.isEmpty()) {
            throw new IllegalArgumentException("slots must not be null or empty");
        }

        int size = slots.size();
        Colour first = slots.get(0);
        Colour previous = first;

        boolean allSame = true;
        boolean allDistinct = true;
        int currentRun = 1;
        int maxRun = 1;

        Set<Colour> seen = new HashSet<>();
        seen.add(first);

        for (int i = 1; i < size; i++) {
            Colour current = slots.get(i);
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
                seen = null; // allow early GC when slotCount >> colourCount
            }
            previous = current;
        }

        return new SpinAnalysis(size, allSame, allDistinct, maxRun);
    }
}
