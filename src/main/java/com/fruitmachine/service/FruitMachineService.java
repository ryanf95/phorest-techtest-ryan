package com.fruitmachine.service;

import com.fruitmachine.domain.FruitMachine;
import com.fruitmachine.domain.MachineConfig;
import com.fruitmachine.domain.SlotSpinner;
import com.fruitmachine.domain.SpinOutcome;
import com.fruitmachine.domain.rule.PrizeEvaluator;
import com.fruitmachine.persistence.FruitMachineEntity;
import com.fruitmachine.persistence.FruitMachineRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Application service coordinating transactional persistence, row-level locking,
 * observability metrics, and pure domain execution for fruit machines.
 */
@Service
public class FruitMachineService {

    public static final String DEFAULT_MACHINE_ID = "default";
    private static final Pattern VALID_MACHINE_ID = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");
    private static final Logger log = LoggerFactory.getLogger(FruitMachineService.class);

    private final FruitMachineRepository repository;
    private final SlotSpinner spinner;
    private final PrizeEvaluator prizeEvaluator;
    private final MeterRegistry meterRegistry;
    private final Counter totalPayoutPenceCounter;
    private final Counter totalFreePlaysCreditedCounter;

    public FruitMachineService(
            FruitMachineRepository repository,
            SlotSpinner spinner,
            PrizeEvaluator prizeEvaluator,
            MeterRegistry meterRegistry
    ) {
        this.repository = repository;
        this.spinner = spinner;
        this.prizeEvaluator = prizeEvaluator;
        this.meterRegistry = meterRegistry;
        this.totalPayoutPenceCounter = Counter.builder("fruitmachine.payout.pence.total")
                .description("Cumulative prize payout in pence across all machines")
                .register(meterRegistry);
        this.totalFreePlaysCreditedCounter = Counter.builder("fruitmachine.freeplays.credited.total")
                .description("Cumulative shortfall free plays credited across all machines")
                .register(meterRegistry);
    }

    @Transactional(readOnly = true)
    public List<MachineSnapshot> listMachines() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(FruitMachineService::toSnapshot)
                .toList();
    }

    @Transactional(readOnly = true)
    public MachineSnapshot getState(String machineId) {
        validateMachineId(machineId);
        FruitMachineEntity entity = repository.findById(machineId)
                .orElseThrow(() -> new MachineNotFoundException(machineId));
        return toSnapshot(entity);
    }

    @Transactional
    public SpinOutcome play(String machineId) {
        validateMachineId(machineId);
        FruitMachineEntity entity = repository.findByIdForUpdate(machineId)
                .orElseThrow(() -> new MachineNotFoundException(machineId));

        FruitMachine machine = entity.toDomain(spinner, prizeEvaluator);
        SpinOutcome outcome = machine.play();

        entity.applyOutcome(outcome);
        repository.save(entity);

        recordPlayMetrics(outcome);

        log.info("Play completed machineId={} prizeType={} payoutPence={} shortfallPence={} "
                        + "freePlaysCredited={} freePlayUsed={} remainingFloatPence={} freePlaysRemaining={}",
                machineId,
                outcome.prizeType(),
                outcome.payoutPence(),
                outcome.shortfallPence(),
                outcome.freePlaysCredited(),
                outcome.freePlayUsed(),
                outcome.remainingFloatPence(),
                outcome.freePlaysRemaining());

        return outcome;
    }

    @Transactional
    public MachineSnapshot configure(String machineId, MachineConfig config, long startingFloatPence) {
        validateMachineId(machineId);
        Objects.requireNonNull(config, "config must not be null");
        if (startingFloatPence < 0) {
            throw new IllegalArgumentException("startingFloatPence must not be negative");
        }

        FruitMachineEntity entity = repository.findByIdForUpdate(machineId)
                .map(existing -> {
                    existing.applyConfiguration(config, startingFloatPence);
                    return existing;
                })
                .orElseGet(() -> new FruitMachineEntity(machineId, config, startingFloatPence));

        FruitMachineEntity saved = repository.save(entity);

        log.info("Machine configured machineId={} slotCount={} colourCount={} k={} playCostPence={} startingFloatPence={}",
                machineId,
                config.slotCount(),
                config.colours().size(),
                config.smallPrizeAdjacentCount(),
                config.playCostPence(),
                startingFloatPence);

        return toSnapshot(saved);
    }

    @Transactional
    public void ensureDefaultMachineExists() {
        if (!repository.existsById(DEFAULT_MACHINE_ID)) {
            repository.save(new FruitMachineEntity(
                    DEFAULT_MACHINE_ID,
                    MachineConfig.defaultConfig(),
                    FruitMachine.DEFAULT_STARTING_FLOAT_PENCE));
            log.info("Seeded default fruit machine id={} startingFloatPence={}",
                    DEFAULT_MACHINE_ID, FruitMachine.DEFAULT_STARTING_FLOAT_PENCE);
        }
    }

    public static void validateMachineId(String machineId) {
        if (machineId == null || !VALID_MACHINE_ID.matcher(machineId).matches()) {
            throw new IllegalArgumentException(
                    "machineId must be 1-64 characters containing only letters, digits, hyphens, or underscores");
        }
    }

    private void recordPlayMetrics(SpinOutcome outcome) {
        Counter.builder("fruitmachine.plays.total")
                .description("Total spins executed")
                .tag("prizeType", outcome.prizeType().name())
                .tag("freePlayUsed", Boolean.toString(outcome.freePlayUsed()))
                .register(meterRegistry)
                .increment();
        if (outcome.payoutPence() > 0) {
            totalPayoutPenceCounter.increment(outcome.payoutPence());
        }
        if (outcome.freePlaysCredited() > 0) {
            totalFreePlaysCreditedCounter.increment(outcome.freePlaysCredited());
        }
    }

    private static MachineSnapshot toSnapshot(FruitMachineEntity entity) {
        return new MachineSnapshot(
                entity.getId(),
                entity.toConfig(),
                entity.getFloatPence(),
                entity.getFreePlaysAvailable()
        );
    }
}
