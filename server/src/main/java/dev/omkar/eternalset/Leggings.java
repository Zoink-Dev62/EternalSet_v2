package dev.omkar.eternalset;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;

import java.util.ArrayList;
import java.util.List;

/** Ability 3: The Unspoken (leggings) - full invisibility while sneaking. */
public final class Leggings {
    private static final String TEAM = "eternalset_stealth";
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private Leggings() {}

    public static boolean isStealthed(Entity e) {
        if (!(e instanceof ServerPlayer sp)) return false;
        State.PlayerData d = State.peek(sp.getUUID());
        return d != null && d.stealth;
    }

    public static void tick(MinecraftServer server, ServerPlayer p, State.PlayerData d, int now) {
        boolean legs = RelicUtil.is(p.getItemBySlot(EquipmentSlot.LEGS), Relic.THE_UNSPOKEN);
        boolean want = legs && p.isShiftKeyDown() && p.isAlive() && !p.isSpectator();
        if (want) {
            if (!d.stealth) {
                d.stealth = true;
                d.hadInvisibility = p.hasEffect(MobEffects.INVISIBILITY);
                nameTag(server, p, d, true);
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false, false));
                broadcastEquipment(server, p, true);
            } else if (now % 5 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false, false));
                broadcastEquipment(server, p, true);
            }
        } else if (d.stealth) {
            end(server, p, d);
        }
    }

    public static void end(MinecraftServer server, ServerPlayer p, State.PlayerData d) {
        d.stealth = false;
        if (!d.hadInvisibility) p.removeEffect(MobEffects.INVISIBILITY);
        nameTag(server, p, d, false);
        broadcastEquipment(server, p, false);
    }

    /** Sends empty (hidden) or real equipment to every other player nearby. */
    private static void broadcastEquipment(MinecraftServer server, ServerPlayer p, boolean hidden) {
        List<Pair<EquipmentSlot, ItemStack>> list = new ArrayList<>();
        for (EquipmentSlot s : SLOTS) {
            list.add(Pair.of(s, hidden ? ItemStack.EMPTY : p.getItemBySlot(s).copy()));
        }
        ClientboundSetEquipmentPacket pkt = new ClientboundSetEquipmentPacket(p.getId(), list);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o != p && o.level() == p.level() && o.distanceToSqr(p) < 16384.0) {
                o.connection.send(pkt);
            }
        }
    }

    /** Hide the name tag via a scoreboard team (only if the player has no team already). */
    private static void nameTag(MinecraftServer server, ServerPlayer p, State.PlayerData d, boolean hide) {
        ServerScoreboard sb = server.getScoreboard();
        PlayerTeam team = sb.getPlayerTeam(TEAM);
        if (hide) {
            if (p.getTeam() != null) return;
            if (team == null) {
                team = sb.addPlayerTeam(TEAM);
                team.setNameTagVisibility(Team.Visibility.NEVER);
            }
            sb.addPlayerToTeam(p.getScoreboardName(), team);
            d.teamApplied = true;
        } else if (d.teamApplied) {
            if (team != null) sb.removePlayerFromTeam(p.getScoreboardName(), team);
            d.teamApplied = false;
        }
    }
}
