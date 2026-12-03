package com.workshopcraft.workshopcore.radiation;

/**
 * Immutable radiation symptom profile. Each per-level field is scaled by {@code amplifier + 1}.
 * Use {@link #builder()} to create a profile, then {@link RadiationProfiles#register} it.
 */
public final class RadiationProfile {
    private final float maxHealthPerLevel;
    private final float regenMultiplierPerLevel;
    private final float nauseaChancePerLevel;
    private final int nauseaDurationPerLevel;
    private final int nauseaInterval;
    private final int damageInterval;
    private final float damageAmountPerLevel;
    private final float minHealth;

    private RadiationProfile(Builder b) {
        this.maxHealthPerLevel = b.maxHealthPerLevel;
        this.regenMultiplierPerLevel = b.regenMultiplierPerLevel;
        this.nauseaChancePerLevel = b.nauseaChancePerLevel;
        this.nauseaDurationPerLevel = Math.max(0, b.nauseaDurationPerLevel);
        this.nauseaInterval = Math.max(1, b.nauseaInterval);
        this.damageInterval = Math.max(1, b.damageInterval);
        this.damageAmountPerLevel = b.damageAmountPerLevel;
        this.minHealth = Math.max(0.0F, b.minHealth);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Max-health change in HP applied per effect level (negative shrinks the bar). */
    public float maxHealthPerLevel() {
        return maxHealthPerLevel;
    }

    /**
     * Natural food-regen scale at level I. Higher levels use {@code pow(this, amplifier + 1)}.
     * {@code 1} leaves regen unchanged; {@code 0.5} is half at level I and a quarter at level II.
     */
    public float regenMultiplierPerLevel() {
        return regenMultiplierPerLevel;
    }

    /** Chance in {@code 0..1} to apply nausea, rolled once per {@link #nauseaInterval}, times level. */
    public float nauseaChancePerLevel() {
        return nauseaChancePerLevel;
    }

    /** Nausea duration in ticks at level I; multiplied by level when applied. */
    public int nauseaDurationPerLevel() {
        return nauseaDurationPerLevel;
    }

    /** Ticks between nausea rolls. Does not scale with level. */
    public int nauseaInterval() {
        return nauseaInterval;
    }

    /** Ticks between radiation damage hits. Does not scale with level. */
    public int damageInterval() {
        return damageInterval;
    }

    /** Radiation damage in HP per hit at level I; multiplied by level and the server multiplier. */
    public float damageAmountPerLevel() {
        return damageAmountPerLevel;
    }

    /**
     * Floor on current health after a radiation damage hit. {@code 1} is half a heart.
     * Set to {@code 0} to allow radiation to kill.
     */
    public float minHealth() {
        return minHealth;
    }

    public static final class Builder {
        private float maxHealthPerLevel;
        private float regenMultiplierPerLevel = 1.0F;
        private float nauseaChancePerLevel;
        private int nauseaDurationPerLevel;
        private int nauseaInterval = 200;
        private int damageInterval = 600;
        private float damageAmountPerLevel;
        private float minHealth = 1.0F;

        private Builder() {
        }

        public Builder maxHealthPerLevel(float value) {
            this.maxHealthPerLevel = value;
            return this;
        }

        public Builder regenMultiplierPerLevel(float value) {
            this.regenMultiplierPerLevel = value;
            return this;
        }

        public Builder nauseaChancePerLevel(float value) {
            this.nauseaChancePerLevel = value;
            return this;
        }

        public Builder nauseaDurationPerLevel(int ticks) {
            this.nauseaDurationPerLevel = ticks;
            return this;
        }

        public Builder nauseaInterval(int ticks) {
            this.nauseaInterval = ticks;
            return this;
        }

        public Builder damageInterval(int ticks) {
            this.damageInterval = ticks;
            return this;
        }

        public Builder damageAmountPerLevel(float value) {
            this.damageAmountPerLevel = value;
            return this;
        }

        public Builder minHealth(float value) {
            this.minHealth = value;
            return this;
        }

        public RadiationProfile build() {
            return new RadiationProfile(this);
        }
    }
}
