package dev.omkar.eternalset;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ability 5: OBLIVION - sneak + right-click freezes everything but the owner for 7 s (30 s cooldown). */
public final class OblivionAbility {
    public static final int RADIUS = 10;
    public static final int DURATION = 140;
    public static final int COOLDOWN = 600;

    private static final String TAG = "eternalset_frozen";
    private static final String TAG_AI = "eternalset_was_noai";
    private static final String TAG_GRAV = "eternalset_was_nograv";

    private static final class Frozen {
        UUID id;
        int endTick;
        double x, y, z;
        boolean wasNoAi, wasNoGravity, isPlayer;
        Vec3 velocity = Vec3.ZERO;
    }

    private static final Map<UUID, Frozen> FROZEN = new HashMap<>();

    private OblivionAbility() {}

    public static boolean isFrozen(Entity e) {
        return FROZEN.containsKey(e.getUUID());
    }

    public static InteractionResult activate(ServerLevel level, ServerPlayer owner) {
        MinecraftServer server = level.getServer();
        State.PlayerData d = State.of(owner);
        int now = server.getTickCount();
        if (now < d.oblivionReady) {
            owner.displayClientMessage(
                    Component.literal("OBLIVION recharging: " + EUtil.secs(d.oblivionReady - now) + "s"), true);
            return InteractionResult.PASS;
        }
        List<Entity> found = level.getEntities(owner, owner.getBoundingBox().inflate(RADIUS), x -> true);
        int count = 0;
        for (Entity e : found) {
            if (e == owner || !e.isAlive() || e.distanceTo(owner) > RADIUS) continue;
            if (e instanceof ServerPlayer sp && sp.isSpectator()) continue;
            if (FROZEN.containsKey(e.getUUID())) continue;
            freeze(e, now + DURATION);
            count++;
        }
        d.oblivionReady = now + COOLDOWN;
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.5f, 0.5f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, owner.getX(), owner.getY() + 1, owner.getZ(),
                80, 4.0, 1.0, 4.0, 0.05);
        owner.displayClientMessage(Component.literal("OBLIVION: time stopped (" + count + " entities)"), true);
        return InteractionResult.SUCCESS;
    }

    private static void freeze(Entity e, int end) {
        Frozen f = new Frozen();
        f.id = e.getUUID();
        f.endTick = end;
        f.x = e.getX();
        f.y = e.getY();
        f.z = e.getZ();
        f.velocity = e.getDeltaMovement();
        f.wasNoGravity = e.isNoGravity();
        e.setNoGravity(true);
        e.addTag(TAG);
        if (f.wasNoGravity) e.addTag(TAG_GRAV);
        if (e instanceof Mob m) {
            f.wasNoAi = m.isNoAi();
            m.setNoAi(true);
            m.setTarget(null);
            if (f.wasNoAi) e.addTag(TAG_AI);
        }
        if (e instanceof ServerPlayer sp) {
            f.isPlayer = true;
            sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DURATION + 10, 255, false, false, true));
        }
        e.setDeltaMovement(Vec3.ZERO);
        FROZEN.put(f.id, f);
    }

    private static void release(Entity e, Frozen f) {
        e.setNoGravity(f.wasNoGravity);
        if (e instanceof Mob m) m.setNoAi(f.wasNoAi);
        if (f.isPlayer && e instanceof ServerPlayer sp) sp.removeEffect(MobEffects.SLOWNESS);
        e.removeTag(TAG);
        e.removeTag(TAG_AI);
        e.removeTag(TAG_GRAV);
        e.setDeltaMovement(f.velocity);
    }

    public static void tick(MinecraftServer server, int now) {
        if (FROZEN.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Frozen>> it = FROZEN.entrySet().iterator(); it.hasNext();) {
            Frozen f = it.next().getValue();
            Entity e = EUtil.find(server, f.id);
            if (e == null || e.isRemoved()) {
                it.remove();
                continue;
            }
            if (now >= f.endTick) {
                release(e, f);
                it.remove();
                continue;
            }
            e.setDeltaMovement(Vec3.ZERO);
            if (e.distanceToSqr(f.x, f.y, f.z) > 0.01) {
                if (e instanceof ServerPlayer sp) {
                    sp.connection.teleport(f.x, f.y, f.z, sp.getYRot(), sp.getXRot());
                } else {
                    e.setPos(f.x, f.y, f.z);
                }
            }
            if (now % 5 == 0 && e.level() instanceof ServerLevel lvl) {
                lvl.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(),
                        3, 0.3, 0.4, 0.3, 0.01);
            }
        }
    }

    /** Frozen entity that was saved/unloaded: restore it so NoAI never persists on disk. */
    public static void onUnload(Entity e) {
        Frozen f = FROZEN.remove(e.getUUID());
        if (f != null) release(e, f);
    }

    /** After a crash, entities may still carry the frozen tag: restore them when they load. */
    public static void onLoad(Entity e) {
        if (!e.getTags().contains(TAG) || FROZEN.containsKey(e.getUUID())) return;
        e.setNoGravity(e.getTags().contains(TAG_GRAV));
        if (e instanceof Mob m) m.setNoAi(e.getTags().contains(TAG_AI));
        e.removeTag(TAG);
        e.removeTag(TAG_AI);
        e.removeTag(TAG_GRAV);
    }

    public static void releaseAll(MinecraftServer server) {
        for (Frozen f : new java.util.ArrayList<>(FROZEN.values())) {
            Entity e = EUtil.find(server, f.id);
            if (e != null) release(e, f);
        }
        FROZEN.clear();
    }
}
