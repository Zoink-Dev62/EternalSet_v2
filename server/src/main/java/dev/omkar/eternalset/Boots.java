package dev.omkar.eternalset;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Abilities;

/**
 * Ability 4: Hellstriders - double-tap jump to fly 10 s, 30 s cooldown.
 * Uses vanilla's own double-tap-jump flight toggle: the server grants "mayfly" while the boots
 * are worn and off cooldown; the first time the client starts flying the 10 s timer starts.
 */
public final class Boots {
    public static final int FLIGHT_TICKS = 200;
    public static final int COOLDOWN_TICKS = 600;

    private Boots() {}

    public static boolean wearing(ServerPlayer p) {
        return RelicUtil.is(p.getItemBySlot(EquipmentSlot.FEET), Relic.HELLSTRIDERS);
    }

    public static void tick(ServerPlayer p, State.PlayerData d, int now) {
        if (p.isCreative() || p.isSpectator()) {
            d.flightActive = false;
            d.grantedFly = false;
            return;
        }
        boolean worn = wearing(p);
        Abilities ab = p.getAbilities();
        if (d.flightActive) {
            if (!worn || now >= d.flightEnd || !ab.flying) {
                endFlight(p, d, now);
                p.displayClientMessage(Component.literal("Flight ended - cooldown 30s"), true);
            }
            return;
        }
        if (worn && now >= d.flightReady) {
            if (!ab.mayfly) {
                ab.mayfly = true;
                d.grantedFly = true;
                p.onUpdateAbilities();
            }
            if (ab.flying) {
                d.flightActive = true;
                d.flightEnd = now + FLIGHT_TICKS;
            }
        } else if (d.grantedFly) {
            revoke(p, d);
        }
    }

    private static void endFlight(ServerPlayer p, State.PlayerData d, int now) {
        revoke(p, d);
        d.flightActive = false;
        d.flightReady = now + COOLDOWN_TICKS;
    }

    public static void revoke(ServerPlayer p, State.PlayerData d) {
        if (p.isCreative() || p.isSpectator()) {
            d.grantedFly = false;
            return;
        }
        Abilities ab = p.getAbilities();
        ab.flying = false;
        ab.mayfly = false;
        d.grantedFly = false;
        p.onUpdateAbilities();
    }
}
