package com.fruitmachine.domain;

import com.fruitmachine.domain.rule.PrizeAward;
import com.fruitmachine.domain.rule.PrizeEvaluationContext;
import com.fruitmachine.domain.rule.PrizeEvaluator;
import com.fruitmachine.domain.rule.SpinAnalysis;

import java.util.List;
import java.util.Objects;

/**
 * Generalised fruit machine domain model supporting variable slot counts,
 * arbitrary colour palettes, configurable adjacent-match thresholds (k),
 * float accounting, and shortfall free plays.
 */
public class FruitMachine {

    public static final long DEFAULT_STARTING_FLOAT_PENCE = 10_000L;

    private final MachineConfig config;
    private final SlotSpinner spinner;
    private final PrizeEvaluator prizeEvaluator;

    private long floatPence;
    private long freePlaysAvailable;

    public FruitMachine() {
        this(MachineConfig.defaultConfig(), DEFAULT_STARTING_FLOAT_PENCE, 0L,
                new SecureRandomSlotSpinner(), PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(long startingFloatPence, long playCostPence, SlotSpinner spinner) {
        this(new MachineConfig(
                        MachineConfig.DEFAULT_SLOT_COUNT,
                        Colour.DEFAULT_COLOURS,
                        MachineConfig.DEFAULT_SMALL_PRIZE_ADJACENT_COUNT,
                        playCostPence),
                startingFloatPence, 0L, spinner, PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(long startingFloatPence, long playCostPence, long initialFreePlays, SlotSpinner spinner) {
        this(new MachineConfig(
                        MachineConfig.DEFAULT_SLOT_COUNT,
                        Colour.DEFAULT_COLOURS,
                        MachineConfig.DEFAULT_SMALL_PRIZE_ADJACENT_COUNT,
                        playCostPence),
                startingFloatPence, initialFreePlays, spinner, PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(MachineConfig config, long startingFloatPence, SlotSpinner spinner) {
        this(config, startingFloatPence, 0L, spinner, PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(
            MachineConfig config,
            long startingFloatPence,
            long initialFreePlays,
            SlotSpinner spinner,
            PrizeEvaluator prizeEvaluator
    ) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        if (startingFloatPence < 0) {
            throw new IllegalArgumentException("starting float must not be negative");
        }
        if (initialFreePlays < 0) {
            throw new IllegalArgumentException("initial freePlays must not be negative");
        }
        this.floatPence = startingFloatPence;
        this.freePlaysAvailable = initialFreePlays;
        this.spinner = Objects.requireNonNull(spinner, "spinner must not be null");
        this.prizeEvaluator = Objects.requireNonNull(prizeEvaluator, "prizeEvaluator must not be null");
    }

    public SpinOutcome play() {
        int slotCount = config.slotCount();
        List<Colour> spunSlots = spinner.spin(slotCount, config.colours());
        if (spunSlots == null || spunSlots.size() != slotCount) {
            int actual = spunSlots == null ? 0 : spunSlots.size();
            throw new IllegalStateException(
                    "Expected " + slotCount + " slots from spinner, but got " + actual);
        }

        long playCostPence = config.playCostPence();
        boolean freePlayUsed = freePlaysAvailable > 0;
        long updatedFloat;
        long updatedFreePlays;
        if (freePlayUsed) {
            updatedFloat = floatPence;
            updatedFreePlays = freePlaysAvailable - 1;
        } else {
            updatedFloat = Math.addExact(floatPence, playCostPence);
            updatedFreePlays = freePlaysAvailable;
        }

        SpinAnalysis analysis = SpinAnalysis.analyse(spunSlots, config.colours().size());
        PrizeEvaluationContext context = new PrizeEvaluationContext(
                analysis, updatedFloat, playCostPence, config.smallPrizeAdjacentCount());
        PrizeAward award = prizeEvaluator.evaluate(context);

        long payoutPence;
        long shortfallPence;
        long freePlaysCredited;

        if (award.rawPrizePence() <= updatedFloat) {
            payoutPence = award.rawPrizePence();
            shortfallPence = 0L;
            freePlaysCredited = 0L;
            updatedFloat -= payoutPence;
        } else {
            payoutPence = updatedFloat;
            shortfallPence = award.rawPrizePence() - payoutPence;
            updatedFloat = 0L;
            if (award.eligibleForShortfallFreePlays()) {
                freePlaysCredited = Math.ceilDiv(shortfallPence, playCostPence);
                updatedFreePlays = Math.addExact(updatedFreePlays, freePlaysCredited);
            } else {
                freePlaysCredited = 0L;
            }
        }

        this.floatPence = updatedFloat;
        this.freePlaysAvailable = updatedFreePlays;

        return new SpinOutcome(
                spunSlots,
                award.prizeType(),
                payoutPence,
                shortfallPence,
                freePlaysCredited,
                freePlayUsed,
                this.floatPence,
                this.freePlaysAvailable
        );
    }

    public MachineConfig getConfig() {
        return config;
    }

    public long getFloatPence() {
        return floatPence;
    }

    public long getPlayCostPence() {
        return config.playCostPence();
    }

    public long getFreePlaysAvailable() {
        return freePlaysAvailable;
    }
}
