package com.fruitmachine.service;

import com.fruitmachine.domain.MachineConfig;

public record MachineSnapshot(
        String id,
        MachineConfig config,
        long floatPence,
        long freePlaysAvailable
) {

    public boolean isFullHousePossible() {
        return config.isFullHousePossible();
    }
}
