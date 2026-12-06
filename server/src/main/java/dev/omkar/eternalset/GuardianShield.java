package dev.omkar.eternalset;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Ability 7: The Guardian - holding the shield grants immortality, powered by mana. */
public final class GuardianShield {
    public static final double MAX_MANA = 100.0;
    private static final double DRAIN_PER_TICK = 10.0 / 20.0;
    private static final double REGEN_PER_TICK = 2.0 / 20.0;
    private static final double MIN_ACTIVATE = 10.0;

    private GuardianShield() {}

    public static boolean holds(ServerPlayer p) {
        return RelicUtil.is(p.getMainHandItem(), Relic.THE_GUARDIAN)
                || RelicUtil.is(p.getOffhandItem(), Relic.THE_GUARDIAN);
    }

    public static void tick(ServerPlayer p, State.PlayerData d) {
        boolean holding = holds(p);
        if (!holding) {
            d.immortal = false;
            d.exhausted = false;
        }
        // regeneration is continuous, including during combat and while active
        d.mana = Math.min(MAX_MANA, d.mana + REGEN_PER_TICK);
        if (holding && !d.exhausted) {
            if (!d.immortal && d.mana >= MIN_ACTIVATE) d.immortal = true;
            if (d.immortal) {
                d.mana -= DRAIN_PER_TICK;
                if (d.mana <= 0) {
                    d.mana = 0;
                    d.immortal = false;
                    d.exhausted = true;
                    p.displayClientMessage(Component.literal("The Guardian: out of mana - immortality ended"), true);
                }
            }
        }
    }

    /** Returns false to cancel the damage. Void / /kill (bypass-invulnerability) still work. */
    public static boolean allowDamage(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof ServerPlayer sp)) return true;
        State.PlayerData d = State.peek(sp.getUUID());
        if (d == null || !d.immortal) return true;
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
