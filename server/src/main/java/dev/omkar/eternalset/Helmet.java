package dev.omkar.eternalset;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Ability 1: The End of All Things (helmet). */
public final class Helmet {
    public static final double RANGE = 30.0;

    private Helmet() {}

    public static boolean wearing(ServerPlayer p) {
        return RelicUtil.is(p.getItemBySlot(EquipmentSlot.HEAD), Relic.THE_END_OF_ALL_THINGS);
    }

    public static void tick(MinecraftServer server, ServerPlayer p, State.PlayerData d, int now) {
        if (wearing(p)) {
            if (now % 20 == 0 || !p.hasEffect(MobEffects.NIGHT_VISION)) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
                d.nightVision = true;
            }
            if (now % 4 == 0) updateGlow(server, p, d);
        } else {
            if (d.nightVision) {
                p.removeEffect(MobEffects.NIGHT_VISION);
                d.nightVision = false;
            }
            clearGlow(p, d);
        }
    }

    private static void updateGlow(MinecraftServer server, ServerPlayer p, State.PlayerData d) {
        ServerLevel level = (ServerLevel) p.level();
        Set<Integer> want = new HashSet<>();
        AABB box = p.getBoundingBox().inflate(RANGE);
        List<Entity> list = level.getEntities(p, box, x -> x instanceof LivingEntity && x.isAlive());
        for (Entity e : list) {
            if (e.distanceTo(p) > RANGE) continue;
            if (Leggings.isStealthed(e)) continue;
            want.add(e.getId());
            setGlow(p, e, true);
        }
        for (UUID tu : d.tracked) {
            ServerPlayer t = server.getPlayerList().getPlayer(tu);
            if (t != null && t.level() == p.level() && t.isAlive() && !Leggings.isStealthed(t)) {
                if (want.add(t.getId())) setGlow(p, t, true);
            }
        }
        for (Integer id : d.glowing) {
            if (!want.contains(id)) {
                Entity old = level.getEntity(id);
                if (old != null) setGlow(p, old, false);
            }
        }
        d.glowing.clear();
        d.glowing.addAll(want);
    }

    public static void clearGlow(ServerPlayer p, State.PlayerData d) {
        if (d.glowing.isEmpty()) return;
        ServerLevel level = (ServerLevel) p.level();
        for (Integer id : d.glowing) {
            Entity e = level.getEntity(id);
            if (e != null) setGlow(p, e, false);
        }
        d.glowing.clear();
    }

    /** Per-viewer glow: only {@code viewer} receives a modified shared-flags byte (bit 6 = glowing). */
    private static void setGlow(ServerPlayer viewer, Entity target, boolean glow) {
        List<SynchedEntityData.DataValue<?>> all = target.getEntityData().packAll();
        if (all == null) return;
        for (SynchedEntityData.DataValue<?> dv : all) {
            if (dv.id() == 0 && dv.value() instanceof Byte b) {
                byte flags = glow ? (byte) (b | 0x40) : b.byteValue();
                List<SynchedEntityData.DataValue<?>> out =
                        List.of(new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, flags));
                viewer.connection.send(new ClientboundSetEntityDataPacket(target.getId(), out));
                return;
            }
        }
    }

    // ---- fight tracking -------------------------------------------------------------------

    public static void onDamage(LivingEntity victim, DamageSource src) {
        if (!(src.getEntity() instanceof ServerPlayer attacker)) return;
        if (!(victim instanceof ServerPlayer target) || attacker == target) return;
        if (wearing(attacker)) State.of(attacker).tracked.add(target.getUUID());
        if (wearing(target)) State.of(target).tracked.add(attacker.getUUID());
    }

    public static void onDeath(LivingEntity dead, DamageSource src) {
        if (!(dead instanceof ServerPlayer dp)) return;
        State.of(dp).tracked.clear(); // owner died -> stop tracking
        for (State.PlayerData pd : State.DATA.values()) pd.tracked.remove(dp.getUUID()); // target died / killed
    }

    // ---- inventory inspection -------------------------------------------------------------

    public static InteractionResult inspect(ServerPlayer viewer, ServerPlayer target) {
        SimpleContainer c = new SimpleContainer(54);
        for (int i = 9; i < 36; i++) c.setItem(i - 9, target.getInventory().getItem(i).copy());
        for (int i = 0; i < 9; i++) c.setItem(27 + i, target.getInventory().getItem(i).copy());
        c.setItem(45, target.getItemBySlot(EquipmentSlot.HEAD).copy());
        c.setItem(46, target.getItemBySlot(EquipmentSlot.CHEST).copy());
        c.setItem(47, target.getItemBySlot(EquipmentSlot.LEGS).copy());
        c.setItem(48, target.getItemBySlot(EquipmentSlot.FEET).copy());
        c.setItem(49, target.getItemBySlot(EquipmentSlot.OFFHAND).copy());
        MenuProvider provider = new SimpleMenuProvider(
                (id, inv, pl) -> new ViewOnlyMenu(id, inv, c),
                Component.literal(target.getScoreboardName() + "'s inventory"));
        viewer.openMenu(provider);
        return InteractionResult.SUCCESS;
    }

    /** Read-only 6-row chest menu: all clicks are ignored. */
    public static final class ViewOnlyMenu extends ChestMenu {
        public ViewOnlyMenu(int id, net.minecraft.world.entity.player.Inventory inv, SimpleContainer c) {
            super(MenuType.GENERIC_9x6, id, inv, c, 6);
        }

        @Override
        public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType type,
                            net.minecraft.world.entity.player.Player player) {
            // read-only
        }

        @Override
        public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) {
            return ItemStack.EMPTY;
        }
    }
}
