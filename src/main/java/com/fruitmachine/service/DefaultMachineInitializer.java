package com.fruitmachine.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the default fruit machine on startup so the service is immediately playable.
 */
@Component
public class DefaultMachineInitializer implements ApplicationRunner {

    private final FruitMachineService fruitMachineService;

    public DefaultMachineInitializer(FruitMachineService fruitMachineService) {
        this.fruitMachineService = fruitMachineService;
    }

    @Override
    public void run(ApplicationArguments args) {
        fruitMachineService.ensureDefaultMachineExists();
    }
}
