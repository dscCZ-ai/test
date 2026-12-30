package com.calculator.client;

import com.calculator.CalculatorMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public class CalculatorClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
			CalculatorMod.id("calculator")
	);

	public static final KeyMapping OPEN_CALCULATOR = KeyMappingHelper.registerKeyMapping(
			new KeyMapping(
					"key.calculator.open",
					InputConstants.Type.KEYBOARD,
					InputConstants.KEY_C,
					CATEGORY
			)
	);

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(CalculatorClient::handleOpenKey);
	}

	private static void handleOpenKey(Minecraft client) {
		while (OPEN_CALCULATOR.consumeClick()) {
			if (client.player == null) {
				continue;
			}
			if (client.gui.screen() instanceof CalculatorScreen) {
				client.gui.setScreen(null);
				continue;
			}
			if (client.gui.screen() == null) {
				client.gui.setScreen(new CalculatorScreen());
			}
		}
	}
}
