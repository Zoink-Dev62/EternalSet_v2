package dev.omkar.eternalset;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

public final class EUtil {
    private EUtil() {}

    public static Entity find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(id);
            if (e != null) return e;
        }
        return null;
    }

    public static MinecraftServer server(ServerPlayer p) {
        return ((ServerLevel) p.level()).getServer();
    }

    public static int secs(int ticks) {
        return (Math.max(ticks, 0) + 19) / 20;
    }

    public static int[] uuidInts(UUID u) {
        long m = u.getMostSignificantBits();
        long l = u.getLeastSignificantBits();
        return new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }

    /** Run a vanilla command silently as the server. Failures are logged. */
    public static void run(MinecraftServer server, String command) {
        try {
            CommandSourceStack src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, command);
        } catch (Exception ex) {
            EternalSetMod.LOGGER.warn("Command failed: {} ({})", command, ex.toString());
        }
    }

    /** Run a vanilla command with a given source (errors are shown to that source). */
    public static void run(MinecraftServer server, CommandSourceStack src, String command) {
        try {
            server.getCommands().performPrefixedCommand(src, command);
        } catch (Exception ex) {
            EternalSetMod.LOGGER.warn("Command failed: {} ({})", command, ex.toString());
        }
    }
}
