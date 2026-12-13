package com.extraarmor.client;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client setup: client config, the mod list's Config button (NeoForge's built-in editor), the Extra Armor screen and key. */
public final class ExtraArmorConfigScreen {
    public static void register(ModContainer container, net.neoforged.bus.api.IEventBus modBus) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, ExtraArmorClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(ExtraArmorScreen::register);
        modBus.addListener(ExtraArmorClient::registerKeys);
    }

    private ExtraArmorConfigScreen() {}
}
