package dev.omkar.eternalset;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * /eternalset give <players> <item|all>
 * /eternalset data <item>      prints the exact /give command (component format)
 * /eternalset list
 * /eternalset reset <players>  clears cooldowns / mana
 */
public final class EternalCommands {
    private EternalCommands() {}

    private static final SuggestionProvider<CommandSourceStack> ITEMS = (ctx, b) -> {
        List<String> ids = new ArrayList<>();
        for (Relic r : Relic.values()) ids.add(r.id);
        ids.add("all");
        return SharedSuggestionProvider.suggest(ids, b);
    };

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("eternalset")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("item", StringArgumentType.word())
                                        .suggests(ITEMS)
                                        .executes(EternalCommands::give))))
                .then(Commands.literal("data")
                        .then(Commands.argument("item", StringArgumentType.word())
                                .suggests(ITEMS)
                                .executes(EternalCommands::data)))
                .then(Commands.literal("list").executes(EternalCommands::list))
                .then(Commands.literal("reset")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(EternalCommands::reset))));
    }

    private static List<Relic> parse(String which) {
        List<Relic> out = new ArrayList<>();
        if (which.equalsIgnoreCase("all")) {
            for (Relic r : Relic.values()) out.add(r);
        } else {
            Relic r = Relic.byId(which.toLowerCase());
            if (r != null) out.add(r);
        }
        return out;
    }

    private static int give(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        String which = StringArgumentType.getString(ctx, "item");
        List<Relic> relics = parse(which);
        if (relics.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Unknown item: " + which));
            return 0;
        }
        for (ServerPlayer t : targets) {
            for (Relic r : relics) {
                EUtil.run(ctx.getSource().getServer(), ctx.getSource(),
                        RelicItems.giveCommand(t.getUUID().toString(), r));
            }
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Gave " + relics.size() + " relic(s) to " + targets.size() + " player(s)."), true);
        return targets.size() * relics.size();
    }

    private static int data(CommandContext<CommandSourceStack> ctx) {
        String which = StringArgumentType.getString(ctx, "item");
        List<Relic> relics = parse(which);
        if (relics.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Unknown item: " + which));
            return 0;
        }
        for (Relic r : relics) {
            ctx.getSource().sendSuccess(() -> Component.literal("/" + RelicItems.giveCommand("@s", r)), false);
        }
        return relics.size();
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        for (Relic r : Relic.values()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    r.id + "  ->  minecraft:" + r.baseItem + "  custom_data={" + RelicUtil.KEY + ":\"" + r.id + "\"}"), false);
        }
        return Relic.values().length;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        for (ServerPlayer t : targets) {
            State.PlayerData d = State.of(t);
            d.oblivionReady = 0;
            d.flightReady = 0;
            d.mana = GuardianShield.MAX_MANA;
            d.exhausted = false;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Reset cooldowns and mana for " + targets.size() + " player(s)."), true);
        return targets.size();
    }
}
