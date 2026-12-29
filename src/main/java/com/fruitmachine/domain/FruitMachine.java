package com.fruitmachine.domain;

import com.fruitmachine.domain.rule.AdjacentMatchRule;
import com.fruitmachine.domain.rule.PrizeAward;
import com.fruitmachine.domain.rule.PrizeEvaluationContext;
import com.fruitmachine.domain.rule.PrizeEvaluator;
import com.fruitmachine.domain.rule.SpinAnalysis;

import java.util.List;
import java.util.Objects;

/**
 * Core fruit machine domain model (Part 2: payouts, float accounting, and shortfall free plays).
 */
public class FruitMachine {

    public static final int DEFAULT_SLOT_COUNT = 4;
    public static final int DEFAULT_SMALL_PRIZE_ADJACENT_COUNT = 2;
    public static final long DEFAULT_STARTING_FLOAT_PENCE = 10_000L;
    public static final long DEFAULT_PLAY_COST_PENCE = 100L;
    public static final long MAX_PLAY_COST_PENCE = Long.MAX_VALUE / AdjacentMatchRule.PAYOUT_MULTIPLIER;

    private final int slotCount;
    private final List<Colour> colours;
    private final int smallPrizeAdjacentCount;
    private final long playCostPence;
    private final SlotSpinner spinner;
    private final PrizeEvaluator prizeEvaluator;

    private long floatPence;
    private long freePlaysAvailable;

    public FruitMachine() {
        this(DEFAULT_STARTING_FLOAT_PENCE, DEFAULT_PLAY_COST_PENCE, 0L,
                new SecureRandomSlotSpinner(), PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(long startingFloatPence, long playCostPence, SlotSpinner spinner) {
        this(startingFloatPence, playCostPence, 0L, spinner, PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(long startingFloatPence, long playCostPence, long initialFreePlays, SlotSpinner spinner) {
        this(startingFloatPence, playCostPence, initialFreePlays, spinner, PrizeEvaluator.defaultEvaluator());
    }

    public FruitMachine(
            long startingFloatPence,
            long playCostPence,
            long initialFreePlays,
            SlotSpinner spinner,
            PrizeEvaluator prizeEvaluator
    ) {
        if (startingFloatPence < 0) {
            throw new IllegalArgumentException("starting float must not be negative");
        }
        if (playCostPence <= 0 || playCostPence > MAX_PLAY_COST_PENCE) {
            throw new IllegalArgumentException(
                    "playCost must be positive and at most " + MAX_PLAY_COST_PENCE);
        }
        if (initialFreePlays < 0) {
            throw new IllegalArgumentException("initial freePlays must not be negative");
        }
        this.slotCount = DEFAULT_SLOT_COUNT;
        this.colours = Colour.DEFAULT_COLOURS;
        this.smallPrizeAdjacentCount = DEFAULT_SMALL_PRIZE_ADJACENT_COUNT;
        this.floatPence = startingFloatPence;
        this.playCostPence = playCostPence;
        this.freePlaysAvailable = initialFreePlays;
        this.spinner = Objects.requireNonNull(spinner, "spinner must not be null");
        this.prizeEvaluator = Objects.requireNonNull(prizeEvaluator, "prizeEvaluator must not be null");
    }

    public SpinOutcome play() {
        List<Colour> spunSlots = spinner.spin(slotCount, colours);
        if (spunSlots == null || spunSlots.size() != slotCount) {
            int actual = spunSlots == null ? 0 : spunSlots.size();
            throw new IllegalStateException(
                    "Expected " + slotCount + " slots from spinner, but got " + actual);
        }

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

        SpinAnalysis analysis = SpinAnalysis.analyse(spunSlots);
        PrizeEvaluationContext context = new PrizeEvaluationContext(
                analysis, updatedFloat, playCostPence, smallPrizeAdjacentCount);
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

    public long getFloatPence() {
        return floatPence;
    }

    public long getPlayCostPence() {
        return playCostPence;
    }

    public long getFreePlaysAvailable() {
        return freePlaysAvailable;
    }
}
