package com.extraarmor.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/extraarmor-client.toml: each player's own settings for the inventory button (also editable
 * in-game: Mods > Extra Armor Slots > Config). Useful when another mod's button sits on top of it.
 */
public final class ExtraArmorClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /** Spots inside the player preview box of the inventory. */
    public enum ButtonPosition { BOTTOM_LEFT, BOTTOM_MIDDLE, BOTTOM_RIGHT, TOP_LEFT, TOP_MIDDLE, TOP_RIGHT }

    public static final ModConfigSpec.BooleanValue SHOW_BUTTON = BUILDER
            .comment("Show the Extra Armor button in the inventory (button mode). The key binding works either way.")
            .define("showButton", true);

    public static final ModConfigSpec.EnumValue<ButtonPosition> BUTTON_POSITION = BUILDER
            .comment("Where the Extra Armor button sits in the player preview box of the inventory.")
            .defineEnum("buttonPosition", ButtonPosition.BOTTOM_LEFT);

    public static final ModConfigSpec.IntValue BUTTON_OFFSET_X = BUILDER
            .comment("Extra pixels to move the button right (negative: left), on top of buttonPosition.")
            .defineInRange("buttonOffsetX", 0, -200, 200);

    public static final ModConfigSpec.IntValue BUTTON_OFFSET_Y = BUILDER
            .comment("Extra pixels to move the button down (negative: up), on top of buttonPosition.")
            .defineInRange("buttonOffsetY", 0, -200, 200);

    public static final ModConfigSpec SPEC = BUILDER.build();

    static boolean showButton() {
        return !SPEC.isLoaded() || SHOW_BUTTON.get();
    }

    static ButtonPosition position() {
        return SPEC.isLoaded() ? BUTTON_POSITION.get() : ButtonPosition.BOTTOM_LEFT;
    }

    static int offsetX() {
        return SPEC.isLoaded() ? BUTTON_OFFSET_X.get() : 0;
    }

    static int offsetY() {
        return SPEC.isLoaded() ? BUTTON_OFFSET_Y.get() : 0;
    }

    private ExtraArmorClientConfig() {}
}
