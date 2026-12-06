package dev.omkar.eternalset;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ability 6: LEVIATHAN - the thrown trident returns to its owner from any distance / dimension.
 * On return, every living entity within 10 blocks of the owner (except the owner) is struck by lightning.
 */
public final class LeviathanAbility {
    private static final Map<UUID, UUID> TRACKED = new HashMap<>(); // trident uuid -> owner uuid

    private LeviathanAbility() {}

    public static void onLoad(Entity e) {
        if (e.getType() != EntityType.TRIDENT || !(e instanceof AbstractArrow arrow)) return;
        ItemStack weapon = arrow.getWeaponItem();
        if (!RelicUtil.is(weapon, Relic.LEVIATHAN)) return;
        if (arrow.getOwner() instanceof ServerPlayer owner) {
            TRACKED.put(e.getUUID(), owner.getUUID());
        }
    }

    public static void onUnload(Entity e) {
        TRACKED.remove(e.getUUID());
    }

    public static void tick(MinecraftServer server, int now) {
        if (TRACKED.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, UUID>> it = TRACKED.entrySet().iterator(); it.hasNext();) {
            Map.Entry<UUID, UUID> en = it.next();
            Entity t = EUtil.find(server, en.getKey());
            if (t == null || t.isRemoved() || !(t instanceof AbstractArrow arrow)) {
                it.remove();
                continue;
            }
            ServerPlayer owner = server.getPlayerList().getPlayer(en.getValue());
            if (owner == null) continue; // wait for the owner to come back online
            boolean settled = t.tickCount > 8 && t.getDeltaMovement().lengthSqr() < 0.01;
            boolean timeout = t.tickCount > 20 * 20;
            boolean voided = t.getY() < -80;
            if (settled || timeout || voided) {
                ItemStack stack = arrow.getWeaponItem() == null ? ItemStack.EMPTY : arrow.getWeaponItem().copy();
                t.discard();
                it.remove();
                giveBack(server, owner, stack, now);
            }
        }
    }

    private static void giveBack(MinecraftServer server, ServerPlayer owner, ItemStack stack, int now) {
        if (!stack.isEmpty() && !owner.getAbilities().instabuild) {
            if (!owner.getInventory().add(stack)) owner.drop(stack, false);
        }
        ServerLevel level = (ServerLevel) owner.level();
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0f, 1.0f);
        State.of(owner).lightningImmuneUntil = now + 60;
        List<Entity> victims = level.getEntities(owner, owner.getBoundingBox().inflate(10),
                x -> x instanceof LivingEntity && x.isAlive());
        for (Entity v : victims) {
            if (v == owner || v.distanceTo(owner) > 10) continue;
            EUtil.run(server, "execute as " + v.getUUID() + " at @s run summon minecraft:lightning_bolt ~ ~ ~");
        }
    }

    /** The owner is spared lightning splash / fire for a few seconds after a return. */
    public static boolean allowDamage(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof ServerPlayer sp)) return true;
        State.PlayerData d = State.peek(sp.getUUID());
        if (d == null) return true;
        int now = EUtil.server(sp).getTickCount();
        if (now < d.lightningImmuneUntil && source.is(DamageTypes.LIGHTNING_BOLT)) {
            sp.clearFire();
            return false;
        }
        return true;
    }
}
