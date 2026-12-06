package dev.omkar.eternalset;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;

public class EternalSetMod implements ModInitializer {
    public static final String MOD_ID = "eternalset";
    public static final Logger LOGGER = LoggerFactory.getLogger("EternalSet");

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                EternalCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(EternalSetMod::onTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(EternalSetMod::onStopping);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onDisconnect(server, handler.getPlayer()));

        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            LeviathanAbility.onLoad(entity);
            Chestplate.onLoad(entity);
            OblivionAbility.onLoad(entity);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            LeviathanAbility.onUnload(entity);
            OblivionAbility.onUnload(entity);
        });

        UseItemCallback.EVENT.register(EternalSetMod::onUseItem);
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
                OblivionAbility.isFrozen(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                OblivionAbility.isFrozen(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> onUseEntity(player, world, hand, entity));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                GuardianShield.allowDamage(entity, source)
                        && LeviathanAbility.allowDamage(entity, source)
                        && Chestplate.allowDamage(entity, source));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            Helmet.onDamage(entity, source);
            Chestplate.onDamage(entity, source);
            EternityMace.onDamage(entity, source, damageTaken);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            Helmet.onDeath(entity, source);
            Chestplate.onDeath(entity);
        });

        LOGGER.info("Eternal Set loaded.");
    }

    private static void onTick(MinecraftServer server) {
        int now = server.getTickCount();
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            State.PlayerData d = State.of(p);
            Helmet.tick(server, p, d, now);
            Leggings.tick(server, p, d, now);
            Boots.tick(p, d, now);
            GuardianShield.tick(p, d);
            ActionBar.tick(server, p, d, now);
        }
        OblivionAbility.tick(server, now);
        LeviathanAbility.tick(server, now);
        Chestplate.tick(server, now);
    }

    private static InteractionResult onUseItem(Player player, Level world, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp) || !(world instanceof ServerLevel level)) return InteractionResult.PASS;
        if (OblivionAbility.isFrozen(sp)) return InteractionResult.FAIL;
        ItemStack stack = sp.getItemInHand(hand);
        if (sp.isShiftKeyDown() && RelicUtil.is(stack, Relic.OBLIVION)) {
            return OblivionAbility.activate(level, sp);
        }
        return InteractionResult.PASS;
    }

    private static InteractionResult onUseEntity(Player player, Level world, InteractionHand hand, Entity entity) {
        if (!(player instanceof ServerPlayer sp) || !(world instanceof ServerLevel)) return InteractionResult.PASS;
        if (OblivionAbility.isFrozen(sp)) return InteractionResult.FAIL;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(entity instanceof ServerPlayer target) || target == sp) return InteractionResult.PASS;
        if (!Helmet.wearing(sp) || Leggings.isStealthed(target)) return InteractionResult.PASS;
        return Helmet.inspect(sp, target);
    }

    private static void onDisconnect(MinecraftServer server, ServerPlayer p) {
        State.PlayerData d = State.peek(p.getUUID());
        if (d != null) {
            Boots.revoke(p, d);
            if (d.stealth) Leggings.end(server, p, d);
            if (d.nightVision) p.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            State.DATA.remove(p.getUUID());
        }
    }

    private static void onStopping(MinecraftServer server) {
        OblivionAbility.releaseAll(server);
        Chestplate.discardAll(server);
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            onDisconnect(server, p);
        }
    }
}
