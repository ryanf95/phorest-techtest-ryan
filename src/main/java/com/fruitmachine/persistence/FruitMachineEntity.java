package com.fruitmachine.persistence;

import com.fruitmachine.domain.Colour;
import com.fruitmachine.domain.FruitMachine;
import com.fruitmachine.domain.MachineConfig;
import com.fruitmachine.domain.SlotSpinner;
import com.fruitmachine.domain.SpinOutcome;
import com.fruitmachine.domain.rule.PrizeEvaluator;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.List;

/**
 * JPA persistence representation of a fruit machine, keeping all ORM concerns
 * out of {@code com.fruitmachine.domain}.
 */
@Entity
@Table(name = "fruit_machines")
public class FruitMachineEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "slot_count", nullable = false)
    private int slotCount;

    @Lob
    @Convert(converter = ColourListConverter.class)
    @Column(name = "colours_json", nullable = false)
    private List<Colour> colours;

    @Column(name = "small_prize_adjacent_count", nullable = false)
    private int smallPrizeAdjacentCount;

    @Column(name = "play_cost_pence", nullable = false)
    private long playCostPence;

    @Column(name = "float_pence", nullable = false)
    private long floatPence;

    @Column(name = "free_plays_available", nullable = false)
    private long freePlaysAvailable;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected FruitMachineEntity() {
        // Required by JPA
    }

    public FruitMachineEntity(String id, MachineConfig config, long startingFloatPence) {
        this.id = id;
        applyConfiguration(config, startingFloatPence);
    }

    public void applyConfiguration(MachineConfig config, long startingFloatPence) {
        this.slotCount = config.slotCount();
        this.colours = List.copyOf(config.colours());
        this.smallPrizeAdjacentCount = config.smallPrizeAdjacentCount();
        this.playCostPence = config.playCostPence();
        this.floatPence = startingFloatPence;
        this.freePlaysAvailable = 0L;
    }

    public void applyOutcome(SpinOutcome outcome) {
        this.floatPence = outcome.remainingFloatPence();
        this.freePlaysAvailable = outcome.freePlaysRemaining();
    }

    public MachineConfig toConfig() {
        return new MachineConfig(slotCount, colours, smallPrizeAdjacentCount, playCostPence);
    }

    public FruitMachine toDomain(SlotSpinner spinner, PrizeEvaluator prizeEvaluator) {
        return new FruitMachine(toConfig(), floatPence, freePlaysAvailable, spinner, prizeEvaluator);
    }

    public String getId() {
        return id;
    }

    public long getFloatPence() {
        return floatPence;
    }

    public long getFreePlaysAvailable() {
        return freePlaysAvailable;
    }
}
