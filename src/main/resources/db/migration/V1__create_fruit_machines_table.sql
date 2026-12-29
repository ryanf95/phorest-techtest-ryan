CREATE TABLE fruit_machines (
    id                         VARCHAR(64) PRIMARY KEY,
    slot_count                 INTEGER     NOT NULL,
    colours_json               TEXT        NOT NULL,
    small_prize_adjacent_count INTEGER     NOT NULL,
    play_cost_pence            BIGINT      NOT NULL,
    float_pence                BIGINT      NOT NULL,
    free_plays_available       BIGINT      NOT NULL,
    version                    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT chk_slot_count CHECK (slot_count >= 2),
    CONSTRAINT chk_small_prize_k CHECK (small_prize_adjacent_count >= 2 AND small_prize_adjacent_count <= slot_count),
    CONSTRAINT chk_play_cost CHECK (play_cost_pence > 0),
    CONSTRAINT chk_float_non_negative CHECK (float_pence >= 0),
    CONSTRAINT chk_free_plays_non_negative CHECK (free_plays_available >= 0)
);
