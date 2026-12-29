package com.fruitmachine.service;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.FruitMachine;
import com.fruitmachine.domain.MachineConfig;
import com.fruitmachine.domain.PrizeType;
import com.fruitmachine.domain.SecureRandomSlotSpinner;
import com.fruitmachine.domain.SlotSpinner;
import com.fruitmachine.domain.SpinOutcome;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class FruitMachineServiceIntegrationTest {

    @TestConfiguration
    static class SwitchableSpinnerConfig {
        static final AtomicReference<SlotSpinner> DELEGATE =
                new AtomicReference<>(new SecureRandomSlotSpinner());

        @Bean
        @Primary
        SlotSpinner switchableSlotSpinner() {
            return (slotCount, colours) -> DELEGATE.get().spin(slotCount, colours);
        }
    }

    @Autowired
    private FruitMachineService service;

    @AfterEach
    void resetSpinner() {
        SwitchableSpinnerConfig.DELEGATE.set(new SecureRandomSlotSpinner());
    }

    @Test
    void defaultMachineIsSeededOnStartup() {
        MachineSnapshot state = service.getState(FruitMachineService.DEFAULT_MACHINE_ID);

        assertThat(state.id()).isEqualTo("default");
        assertThat(state.config()).isEqualTo(MachineConfig.defaultConfig());
        assertThat(state.floatPence()).isEqualTo(FruitMachine.DEFAULT_STARTING_FLOAT_PENCE);
        assertThat(state.freePlaysAvailable()).isZero();
    }

    @Test
    void configuresAndPersistsMachineWithHundredsOfColours() {
        String machineId = "large-" + UUID.randomUUID().toString().substring(0, 8);
        List<Colour> fiveHundredColours = IntStream.range(0, 500)
                .mapToObj(i -> new Colour("shade-" + i))
                .toList();
        MachineConfig config = new MachineConfig(12, fiveHundredColours, 3, 250L);

        MachineSnapshot created = service.configure(machineId, config, 50_000L);
        MachineSnapshot reloaded = service.getState(machineId);

        assertThat(created).isEqualTo(reloaded);
        assertThat(reloaded.config().colours()).hasSize(500);
        assertThat(reloaded.floatPence()).isEqualTo(50_000L);
        assertThat(reloaded.isFullHousePossible()).isTrue();
    }

    @Test
    void persistsFloatAndFreePlayStateAcrossTransactions() {
        String machineId = "shortfall-" + UUID.randomUUID().toString().substring(0, 8);
        service.configure(machineId, MachineConfig.defaultConfig(), 150L);

        // Spin 1: Small prize (500p) against 150 + 100 = 250p float -> pays 250p, shortfall 250p -> 3 free plays
        SwitchableSpinnerConfig.DELEGATE.set((count, colours) ->
                List.of(Colour.BLACK, Colour.BLACK, Colour.WHITE, Colour.GREEN));
        SpinOutcome first = service.play(machineId);

        assertThat(first.prizeType()).isEqualTo(PrizeType.SMALL_PRIZE);
        assertThat(first.freePlaysCredited()).isEqualTo(3L);
        assertThat(service.getState(machineId).floatPence()).isZero();
        assertThat(service.getState(machineId).freePlaysAvailable()).isEqualTo(3L);

        // Spin 2: Losing spin consumes 1 free play without growing float
        SwitchableSpinnerConfig.DELEGATE.set((count, colours) ->
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK));
        SpinOutcome second = service.play(machineId);

        assertThat(second.freePlayUsed()).isTrue();
        assertThat(second.freePlaysRemaining()).isEqualTo(2L);
        assertThat(service.getState(machineId).floatPence()).isZero();
        assertThat(service.getState(machineId).freePlaysAvailable()).isEqualTo(2L);

        // Reconfigure resets float and free plays
        MachineSnapshot reset = service.configure(machineId, MachineConfig.defaultConfig(), 2_000L);
        assertThat(reset.floatPence()).isEqualTo(2_000L);
        assertThat(reset.freePlaysAvailable()).isZero();
    }

    @Test
    void rejectsUnknownOrInvalidMachineIds() {
        assertThatThrownBy(() -> service.getState("does-not-exist"))
                .isInstanceOf(MachineNotFoundException.class);
        assertThatThrownBy(() -> service.play("does-not-exist"))
                .isInstanceOf(MachineNotFoundException.class);
        assertThatThrownBy(() -> service.getState("../bad/id"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("machineId");
    }

    @Test
    void concurrentPlaysDoNotLoseFloatUpdatesUnderPessimisticLocking() throws Exception {
        String machineId = "concurrent-" + UUID.randomUUID().toString().substring(0, 8);
        long startingFloat = 1_000L;
        long playCost = 100L;
        int concurrentSpins = 20;

        service.configure(machineId, MachineConfig.defaultConfig(), startingFloat);
        SwitchableSpinnerConfig.DELEGATE.set((count, colours) ->
                List.of(Colour.BLACK, Colour.WHITE, Colour.GREEN, Colour.BLACK));

        CountDownLatch ready = new CountDownLatch(concurrentSpins);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(concurrentSpins)) {
            List<Future<SpinOutcome>> futures = new ArrayList<>(concurrentSpins);
            for (int i = 0; i < concurrentSpins; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return service.play(machineId);
                }));
            }
            ready.await();
            start.countDown();

            for (Future<SpinOutcome> future : futures) {
                SpinOutcome outcome = future.get();
                assertThat(outcome.prizeType()).isEqualTo(PrizeType.NONE);
            }
        }

        MachineSnapshot finalState = service.getState(machineId);
        assertThat(finalState.floatPence())
                .isEqualTo(startingFloat + (concurrentSpins * playCost));
    }
}
