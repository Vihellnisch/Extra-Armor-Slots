package com.extraarmor.client;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client setup: the mod list's Config button (NeoForge's built-in editor) and the Extra Armor screen. */
public final class ExtraArmorConfigScreen {
    public static void register(ModContainer container, net.neoforged.bus.api.IEventBus modBus) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(ExtraArmorScreen::register);
    }

    private ExtraArmorConfigScreen() {}
}
