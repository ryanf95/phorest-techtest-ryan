package com.fruitmachine.domain;

import java.util.List;

/**
 * Strategy for generating slot colours on a spin.
 * Abstracted behind a functional interface so production uses {@link SecureRandomSlotSpinner}
 * while unit tests can supply deterministic outcomes.
 */
@FunctionalInterface
public interface SlotSpinner {

    List<Colour> spin(int slotCount, List<Colour> availableColours);
}
