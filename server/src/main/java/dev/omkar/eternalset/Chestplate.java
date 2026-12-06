package dev.omkar.eternalset;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ability 2: Vardariya's Heart. Below 4 HP after a PLAYER attack, five zombie guardians spawn and hunt ONLY that
 * attacker. Dead guardians are replaced to keep five. All guardians despawn when owner or target dies / leaves.
 */
public final class Chestplate {
    public static final int COUNT = 5;
    private static final String TAG = "eternalset_guardian";

    private static final class Session {
        UUID owner;
        UUID target;
        final Set<UUID> guardians = new LinkedHashSet<>();
        int nextFill;
    }

    private static final class G {
        int stage = 0;
        int stageTick = 0;
        int lastLaunch = -1000;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();   // by owner
    private static final Map<UUID, Session> BY_GUARDIAN = new HashMap<>();
    private static final Map<UUID, G> GSTATE = new HashMap<>();
    private static final Set<UUID> ORPHANS = new HashSet<>();

    private Chestplate() {}

    public static boolean wearing(ServerPlayer p) {
        return RelicUtil.is(p.getItemBySlot(EquipmentSlot.CHEST), Relic.VARDARIYAS_HEART);
    }

    // ---- events ---------------------------------------------------------------------------

    public static void onDamage(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof ServerPlayer owner) || !wearing(owner)) return;
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == owner) return;
        if (owner.getHealth() >= 4.0f || !owner.isAlive()) return;
        if (SESSIONS.containsKey(owner.getUUID())) return;
        MinecraftServer server = EUtil.server(owner);
        Session s = new Session();
        s.owner = owner.getUUID();
        s.target = attacker.getUUID();
        SESSIONS.put(s.owner, s);
        owner.sendSystemMessage(Component.literal("Vardariya's Heart: your guardians answer."));
        for (int i = 0; i < COUNT; i++) {
            if (!spawnOne(server, s, owner)) break;
        }
    }

    public static void onDeath(LivingEntity dead) {
        UUID id = dead.getUUID();
        MinecraftServer server = dead.level().getServer();
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            if (s.owner.equals(id) || s.target.equals(id)) end(server, s);
        }
    }

    /** false = cancel damage. Guardians only hurt their target; the owner cannot hurt them. */
    public static boolean allowDamage(LivingEntity victim, DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker != null) {
            Session s = BY_GUARDIAN.get(attacker.getUUID());
            if (s != null) return victim.getUUID().equals(s.target);
        }
        Session vs = BY_GUARDIAN.get(victim.getUUID());
        if (vs != null && attacker != null && attacker.getUUID().equals(vs.owner)) return false;
        return true;
    }

    public static void onLoad(Entity e) {
        if (e.getTags().contains(TAG) && !BY_GUARDIAN.containsKey(e.getUUID())) {
            ORPHANS.add(e.getUUID()); // left over from a crash/restart: removed on the next tick
        }
    }

    // ---- tick -----------------------------------------------------------------------------

    public static void tick(MinecraftServer server, int now) {
        if (!ORPHANS.isEmpty()) {
            for (UUID id : new ArrayList<>(ORPHANS)) {
                Entity e = EUtil.find(server, id);
                if (e != null && !BY_GUARDIAN.containsKey(id)) e.discard();
            }
            ORPHANS.clear();
        }
        if (SESSIONS.isEmpty()) return;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
            ServerPlayer target = server.getPlayerList().getPlayer(s.target);
            if (owner == null || target == null || !owner.isAlive() || !target.isAlive()) {
                end(server, s);
                continue;
            }
            for (Iterator<UUID> it = s.guardians.iterator(); it.hasNext();) {
                UUID gid = it.next();
                Entity e = EUtil.find(server, gid);
                if (e == null || !e.isAlive()) {
                    it.remove();
                    BY_GUARDIAN.remove(gid);
                    GSTATE.remove(gid);
                    continue;
                }
                if (e instanceof Mob mob) ai(server, mob, target, now);
            }
            if (now >= s.nextFill) {
                s.nextFill = now + 20;
                if (s.guardians.size() < COUNT) spawnOne(server, s, owner);
            }
        }
    }

    public static void end(MinecraftServer server, Session s) {
        for (UUID gid : new ArrayList<>(s.guardians)) {
            Entity e = EUtil.find(server, gid);
            if (e != null) e.discard();
            BY_GUARDIAN.remove(gid);
            GSTATE.remove(gid);
        }
        s.guardians.clear();
        SESSIONS.remove(s.owner);
    }

    public static void discardAll(MinecraftServer server) {
        for (Session s : new ArrayList<>(SESSIONS.values())) end(server, s);
    }

    // ---- spawning -------------------------------------------------------------------------

    private static boolean spawnOne(MinecraftServer server, Session s, ServerPlayer owner) {
        UUID gid = UUID.randomUUID();
        s.guardians.add(gid);
        BY_GUARDIAN.put(gid, s);
        GSTATE.put(gid, new G());
        double ang = Math.toRadians(72.0 * s.guardians.size());
        String dx = String.format(Locale.ROOT, "%.2f", Math.cos(ang) * 3.0);
        String dz = String.format(Locale.ROOT, "%.2f", Math.sin(ang) * 3.0);
        int[] u = EUtil.uuidInts(gid);
        EUtil.run(server, "execute as " + owner.getUUID() + " at @s run summon minecraft:zombie ~" + dx + " ~ ~" + dz
                + " {UUID:[I;" + u[0] + "," + u[1] + "," + u[2] + "," + u[3] + "],Tags:[\"" + TAG + "\"],PersistenceRequired:1b}");
        Entity e = EUtil.find(server, gid);
        if (!(e instanceof Mob mob)) {
            s.guardians.remove(gid);
            BY_GUARDIAN.remove(gid);
            GSTATE.remove(gid);
            EternalSetMod.LOGGER.warn("Zombie guardian summon failed (see command error above).");
            return false;
        }
        equip(server, mob);
        return true;
    }

    private static void equip(MinecraftServer server, Mob mob) {
        String id = mob.getUUID().toString();
        String armor = "[enchantments={\"minecraft:protection\":4,\"minecraft:unbreaking\":3,\"minecraft:vanishing_curse\":1}]";
        EUtil.run(server, "item replace entity " + id + " armor.head with minecraft:netherite_helmet" + armor);
        EUtil.run(server, "item replace entity " + id + " armor.chest with minecraft:netherite_chestplate" + armor);
        EUtil.run(server, "item replace entity " + id + " armor.legs with minecraft:netherite_leggings" + armor);
        EUtil.run(server, "item replace entity " + id + " armor.feet with minecraft:netherite_boots" + armor);
        EUtil.run(server, "item replace entity " + id + " weapon.mainhand with minecraft:netherite_sword"
                + "[enchantments={\"minecraft:sharpness\":10,\"minecraft:fire_aspect\":2,\"minecraft:knockback\":2,\"minecraft:vanishing_curse\":1}]");
        EUtil.run(server, "item replace entity " + id + " weapon.offhand with minecraft:mace"
                + "[enchantments={\"minecraft:density\":5,\"minecraft:breach\":4,\"minecraft:vanishing_curse\":1}]");
        EUtil.run(server, "attribute " + id + " minecraft:max_health base set 100");
        EUtil.run(server, "attribute " + id + " minecraft:attack_damage base set 6");
        EUtil.run(server, "attribute " + id + " minecraft:movement_speed base set 0.3");
        EUtil.run(server, "attribute " + id + " minecraft:follow_range base set 64");
        EUtil.run(server, "attribute " + id + " minecraft:knockback_resistance base set 1");
        EUtil.run(server, "attribute " + id + " minecraft:armor base set 10");        // + gear = max 30
        EUtil.run(server, "attribute " + id + " minecraft:armor_toughness base set 8"); // + gear = max 20
        EUtil.run(server, "effect give " + id + " minecraft:fire_resistance infinite 0 true");
        mob.setHealth(mob.getMaxHealth());
        mob.setPersistenceRequired();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setDropChance(slot, 0.0f);
        }
        mob.setCustomName(Component.literal("Zombie Guardian"));
        mob.setCustomNameVisible(false);
    }

    // ---- guardian AI (wind-charge launch + mace smash) ------------------------------------

    private static void ai(MinecraftServer server, Mob mob, ServerPlayer target, int now) {
        G g = GSTATE.computeIfAbsent(mob.getUUID(), k -> new G());
        boolean sameLevel = mob.level() == target.level();
        if (sameLevel) {
            if (mob.getTarget() != target) mob.setTarget(target);
        } else if (mob.getTarget() != null) {
            mob.setTarget(null);
        }
        if (!sameLevel) return;
        ServerLevel level = (ServerLevel) mob.level();
        double dist = mob.distanceTo(target);
        if (g.stage == 0) {
            if (mob.onGround() && dist >= 6 && dist <= 28 && now - g.lastLaunch >= 100 && mob.hasLineOfSight(target)) {
                g.stage = 1;
                g.stageTick = now;
                g.lastLaunch = now;
                swapHands(mob);
                EUtil.run(server, "execute as " + mob.getUUID()
                        + " at @s run summon minecraft:wind_charge ~ ~-0.2 ~ {Motion:[0.0,-1.5,0.0]}");
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 1.0f, 1.0f);
                level.sendParticles(ParticleTypes.GUST, mob.getX(), mob.getY() + 0.2, mob.getZ(), 6, 0.3, 0.1, 0.3, 0.0);
            }
        } else {
            if (now - g.stageTick == 3) {
                Vec3 dir = target.position().subtract(mob.position());
                Vec3 h = new Vec3(dir.x, 0, dir.z).normalize();
                Vec3 v = mob.getDeltaMovement();
                double vy = v.y < 0.5 ? 0.9 : v.y; // fallback if the real wind charge did not lift it
                mob.setDeltaMovement(h.x * 0.85, vy, h.z * 0.85);
            }
            if ((now - g.stageTick > 20 && mob.onGround()) || now - g.stageTick > 120) {
                g.stage = 0;
                swapHands(mob); // back to the sword
            }
        }
    }

    private static void swapHands(Mob mob) {
        ItemStack main = mob.getItemBySlot(EquipmentSlot.MAINHAND).copy();
        ItemStack off = mob.getItemBySlot(EquipmentSlot.OFFHAND).copy();
        mob.setItemSlot(EquipmentSlot.MAINHAND, off);
        mob.setItemSlot(EquipmentSlot.OFFHAND, main);
    }
}
