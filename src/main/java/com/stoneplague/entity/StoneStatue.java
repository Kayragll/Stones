package com.stoneplague.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * Taşa dönüşmüş bir oyuncunun heykeli. Her zaman taştır;
 * davranışı diğer taş canlılarla aynıdır (StoneBrain).
 */
public class StoneStatue extends PathfinderMob {
    public StoneStatue(EntityType<? extends StoneStatue> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    // ---- Türe özel davranış kancaları (StoneBrain çağırır) ----

    /** Her sunucu tick'inde, donmuş olsun olmasın. */
    public void stoneTick(ServerLevel level, boolean frozen) {}

    /** Söndürmek için ışıklara yürür mü? */
    public boolean walksToLights() {
        return true;
    }

    /** moveSpeed çarpanı. */
    public double speedFactor() {
        return 1.0;
    }

    /** Yol bulamazsa dümdüz yürüyüp önündeki blokları kırar mı? */
    public boolean breaksBlocks() {
        return false;
    }
}
