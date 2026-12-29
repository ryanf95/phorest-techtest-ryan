package com.fruitmachine.service;

public class MachineNotFoundException extends RuntimeException {

    private final String machineId;

    public MachineNotFoundException(String machineId) {
        super("Fruit machine not found: " + machineId);
        this.machineId = machineId;
    }

    public String getMachineId() {
        return machineId;
    }
}
