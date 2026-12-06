package dev.omkar.eternalset;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One combined action-bar line: cooldowns, flight, mana, tracking. */
public final class ActionBar {
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private ActionBar() {}

    public static void tick(MinecraftServer server, ServerPlayer p, State.PlayerData d, int now) {
        if (now % 10 != 0) return;
        List<String> parts = new ArrayList<>();
        if (RelicUtil.is(p.getMainHandItem(), Relic.OBLIVION) || RelicUtil.is(p.getOffhandItem(), Relic.OBLIVION)) {
            parts.add(d.oblivionReady > now ? "OBLIVION " + EUtil.secs(d.oblivionReady - now) + "s" : "OBLIVION ready");
        }
        if (Boots.wearing(p) && !p.isCreative() && !p.isSpectator()) {
            if (d.flightActive) parts.add("Flight " + EUtil.secs(d.flightEnd - now) + "s");
            else if (d.flightReady > now) parts.add("Flight CD " + EUtil.secs(d.flightReady - now) + "s");
            else parts.add("Flight ready");
        }
        if (GuardianShield.holds(p) || d.mana < GuardianShield.MAX_MANA - 0.5) {
            parts.add("Mana " + (int) d.mana + "/100" + (d.immortal ? " IMMORTAL" : ""));
        }
        if (Helmet.wearing(p) && !d.tracked.isEmpty()) {
            int shown = 0;
            for (UUID tu : d.tracked) {
                ServerPlayer t = server.getPlayerList().getPlayer(tu);
                if (t == null || shown >= 2) continue;
                shown++;
                if (t.level() == p.level()) {
                    parts.add("Tracking " + t.getScoreboardName() + " " + (int) p.distanceTo(t) + "m " + arrow(p, t));
                } else {
                    parts.add("Tracking " + t.getScoreboardName() + " (" + t.level().dimension().identifier().getPath() + ")");
                }
            }
        }
        if (!parts.isEmpty()) p.displayClientMessage(Component.literal(String.join("  |  ", parts)), true);
    }

    private static String arrow(ServerPlayer p, Entity t) {
        double dx = t.getX() - p.getX();
        double dz = t.getZ() - p.getZ();
        double bearing = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = Mth.wrapDegrees((float) (bearing - p.getYRot()));
        int idx = ((int) Math.round(rel / 45.0) + 8) % 8;
        return ARROWS[idx];
    }
}
