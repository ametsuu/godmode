package com.example.godmode;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class GodMode implements ModInitializer {
	/** Последнее безопасное место, чтобы спасать из пустоты. */
	private record SafeSpot(ServerLevel level, Vec3 pos) {}

	/** Игроки с включённым режимом (значение может быть null, пока нет безопасной точки). */
	private static final Map<UUID, SafeSpot> ENABLED = new HashMap<>();

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(TogglePayload.TYPE, TogglePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(TogglePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();

			// В одиночной игре можно всегда (владельцу), на сервере только операторам
			boolean allowed = context.server().isSingleplayerOwner(player.nameAndId())
					|| player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
			if (!allowed) {
				player.sendOverlayMessage(Component.translatable("message.godmode.denied"));
				return;
			}

			UUID id = player.getUUID();
			if (ENABLED.containsKey(id)) {
				ENABLED.remove(id);
				player.sendOverlayMessage(Component.translatable("message.godmode.off"));
			} else {
				ENABLED.put(id, null);
				restore(player);
				player.sendOverlayMessage(Component.translatable("message.godmode.on"));
			}
		});

		// Отменяем любой урон и любую смерть
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !isProtected(entity));
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!isProtected(entity)) return true;
			restore((ServerPlayer) entity);
			return false;
		});

		// Каждый тик: здоровье, голод, воздух, огонь, заморозка, пустота
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				UUID id = player.getUUID();
				if (!ENABLED.containsKey(id)) continue;

				restore(player);
				ServerLevel level = player.level();

				if (player.onGround()) {
					ENABLED.put(id, new SafeSpot(level, player.position()));
				} else if (player.getY() < level.getMinY() - 20) {
					SafeSpot spot = ENABLED.get(id);
					if (spot != null && spot.level() == level) {
						player.resetFallDistance();
						player.teleportTo(spot.pos().x, spot.pos().y, spot.pos().z);
					}
				}
			}
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				ENABLED.remove(handler.player.getUUID()));
	}

	private static boolean isProtected(LivingEntity entity) {
		return entity instanceof ServerPlayer && ENABLED.containsKey(entity.getUUID());
	}

	private static void restore(ServerPlayer player) {
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0F);
		player.setAirSupply(player.getMaxAirSupply());
		player.clearFire();
		player.setTicksFrozen(0);
	}
}
