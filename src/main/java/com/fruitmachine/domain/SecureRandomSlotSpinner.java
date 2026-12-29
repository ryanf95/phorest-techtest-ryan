package com.fruitmachine.domain;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Cryptographically strong {@link SlotSpinner} backed by {@link SecureRandom}
 * to avoid predictable PRNG sequences (OWASP A02).
 */
public final class SecureRandomSlotSpinner implements SlotSpinner {

    private final SecureRandom secureRandom;

    public SecureRandomSlotSpinner() {
        this(new SecureRandom());
    }

    public SecureRandomSlotSpinner(SecureRandom secureRandom) {
        this.secureRandom = Objects.requireNonNull(secureRandom, "secureRandom must not be null");
    }

    @Override
    public List<Colour> spin(int slotCount, List<Colour> availableColours) {
        if (slotCount < 1) {
            throw new IllegalArgumentException("slotCount must be at least 1");
        }
        if (availableColours == null || availableColours.isEmpty()) {
            throw new IllegalArgumentException("availableColours must not be null or empty");
        }

        int paletteSize = availableColours.size();
        List<Colour> result = new ArrayList<>(slotCount);
        for (int i = 0; i < slotCount; i++) {
            result.add(availableColours.get(secureRandom.nextInt(paletteSize)));
        }
        return Collections.unmodifiableList(result);
    }
}
