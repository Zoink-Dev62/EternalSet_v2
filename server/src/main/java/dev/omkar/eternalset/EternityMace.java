package dev.omkar.eternalset;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Ability 8: ETERNITY - a mace smash releases a shockwave. Knockback and block breaking scale with the damage dealt.
 * Blocks are broken only if their blast resistance is below the local shockwave power; unbreakable blocks
 * (bedrock, barriers, ...), spawn-protected / claim-protected blocks are never broken.
 */
public final class EternityMace {
    private EternityMace() {}

    public static void onDamage(LivingEntity victim, DamageSource src, float damage) {
        if (!(src.getEntity() instanceof ServerPlayer attacker)) return;
        if (src.getDirectEntity() != attacker) return;
        if (!RelicUtil.is(attacker.getMainHandItem(), Relic.ETERNITY)) return;
        // same condition vanilla uses for a mace smash
        if (attacker.fallDistance <= 1.5 || attacker.isFallFlying()) return;
        shockwave((ServerLevel) attacker.level(), attacker, victim.position(), Math.max(damage, 1.0f));
    }

    private static void shockwave(ServerLevel level, ServerPlayer attacker, Vec3 center, float damage) {
        float power = Math.min(damage * 0.4f, 40.0f);            // blast-resistance budget
        int radius = (int) Mth.clamp(2.0f + damage * 0.12f, 2.0f, 10.0f);
        double kbRadius = radius * 1.5;

        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0f, 0.8f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, center.x, center.y + 0.2, center.z, 1, 0, 0, 0, 0);

        // knockback
        AABB box = new AABB(center, center).inflate(kbRadius);
        List<Entity> list = level.getEntities(attacker, box, x -> x instanceof LivingEntity && x.isAlive());
        float strength = Mth.clamp(0.5f + damage * 0.03f, 0.5f, 3.5f);
        for (Entity e : list) {
            double dist = e.position().distanceTo(center);
            if (dist > kbRadius) continue;
            double fall = 1.0 - dist / kbRadius;
            double hx = e.getX() - center.x;
            double hz = e.getZ() - center.z;
            double len = Math.sqrt(hx * hx + hz * hz);
            if (len < 1.0e-3) {
                hx = 1;
                hz = 0;
                len = 1;
            }
            double s = strength * fall;
            e.setDeltaMovement(e.getDeltaMovement().add(hx / len * s, 0.25 + s * 0.25, hz / len * s));
            if (e instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
        }

        // block breaking
        BlockPos c = BlockPos.containing(center);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (dist > radius) continue;
                    m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    BlockState state = level.getBlockState(m);
                    if (state.isAir() || !state.getFluidState().isEmpty()) continue;
                    if (state.getDestroySpeed(level, m) < 0) continue;   // bedrock, barrier, end portal frame, ...
                    float local = (float) (power * (1.0 - dist / (radius + 1.0)));
                    if (state.getBlock().getExplosionResistance() > local) continue;
                    BlockPos pos = m.immutable();
                    if (!attacker.mayInteract(level, pos)) continue;     // spawn / world-border protection
                    BlockEntity be = level.getBlockEntity(pos);
                    if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, attacker, pos, state, be)) continue; // claim mods
                    level.destroyBlock(pos, true, attacker);
                }
            }
        }
    }
}
