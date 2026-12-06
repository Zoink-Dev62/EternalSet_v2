package dev.omkar.eternalset;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** In-memory per-player state. Cleaned on disconnect / server stop. */
public final class State {
    private State() {}

    public static final Map<UUID, PlayerData> DATA = new HashMap<>();

    public static PlayerData of(ServerPlayer p) {
        return DATA.computeIfAbsent(p.getUUID(), k -> new PlayerData());
    }

    public static PlayerData peek(UUID id) {
        return DATA.get(id);
    }

    public static final class PlayerData {
        // Oblivion
        public int oblivionReady = 0;
        // Hellstriders flight
        public boolean flightActive = false;
        public boolean grantedFly = false;
        public int flightEnd = 0;
        public int flightReady = 0;
        // Guardian shield
        public double mana = GuardianShield.MAX_MANA;
        public boolean immortal = false;
        public boolean exhausted = false;
        // Helmet
        public boolean nightVision = false;
        public final Set<Integer> glowing = new HashSet<>();
        public final Set<UUID> tracked = new LinkedHashSet<>();
        // Leggings
        public boolean stealth = false;
        public boolean hadInvisibility = false;
        public boolean teamApplied = false;
        // Leviathan
        public int lightningImmuneUntil = 0;
    }
}
