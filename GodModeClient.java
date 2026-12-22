package com.example.godmode.client;

import com.example.godmode.TogglePayload;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class GodModeClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("godmode", "main"));

		KeyMapping toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.godmode.toggle",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_INSERT,
				category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggle.consumeClick()) {
				if (client.player == null) continue;

				if (ClientPlayNetworking.canSend(TogglePayload.TYPE)) {
					ClientPlayNetworking.send(TogglePayload.INSTANCE);
				} else {
					client.player.sendOverlayMessage(Component.translatable("message.godmode.no_server"));
				}
			}
		});
	}
}
