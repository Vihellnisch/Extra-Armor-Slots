package com.extraarmor.tour;

import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * Client half of the "real input" stops: drives the game the way a player does (clicking slots in the
 * creative / survival inventory, pressing the stratagem keys, jumping to open an elytra) so the server
 * sees exactly the packets a real player sends.
 */
final class ExtraArmorTourFlows {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Progress inside the current stop: the client can skip server tick numbers, so act on "at or after". */
    private static String stop = "";
    private static int step;

    static void tick(Minecraft mc, String name, int within) {
        if (!name.equals(stop)) {
            stop = name;
            step = 0;
        }
        try {
            switch (name) {
                case "creative_place" -> creativePlace(mc, within);
                case "survival_place" -> survivalPlace(mc, within);
                case "stratagem_keys" -> stratagemKeys(mc, within);
                case "elytra_glide", "elytra_glide_back" -> elytraGlide(mc, within);
                case "button_inventory", "button_open", "button_place", "button_back" -> buttonFlow(mc, name, within);
                case "looks_cos_hidden_front" -> looks(mc, within, true, null, "minecraft:diamond", "minecraft:netherite");
                case "looks_cos_pieces_front" -> looks(mc, within, false, "minecraft:golden", null, "minecraft:netherite");
                case "looks_cos_first_person" -> looks(mc, within, true, null, "minecraft:diamond", "minecraft:netherite");
                case "looks_meka_extra_front" -> looks(mc, within, false, null, "minecraft:diamond", "mekanism:mekasuit");
                case "looks_meka_normal_front" -> looks(mc, within, false, null, "mekanism:mekasuit", "minecraft:netherite");
                case "looks_all_meka_extra_front" -> looks(mc, within, false, null, "minecraft:diamond", "mekanism:mekasuit");
                case "looks_all_meka_normal_front" -> looks(mc, within, false, null, "mekanism:mekasuit", "minecraft:netherite");
                case "looks_all_cos_hidden_front" -> looks(mc, within, true, null, "minecraft:diamond", "mekanism:mekasuit");
                case "button_creative" -> buttonCreative(mc, within);
                case "bugrepro_survival" -> reproSurvival(mc, within);
                case "bugrepro_creative" -> reproCreative(mc, within);
                case "bugrepro_tabs" -> reproTabs(mc, within);
                case "button_moved" -> buttonMoved(mc, within);
                case "button_key" -> buttonKey(mc, within);
                case "update_check" -> updateScreen(mc, within);
                case "ten_sets_screen" -> {
                    if (!ExtraArmorTour.SHOWCASE) nextPage(mc, within);
                }
                default -> {
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.error("TOUR flow {} failed at {}", name, within, e);
        }
    }

    private static void creativePlace(Minecraft mc, int within) throws ReflectiveOperationException {
        if (within >= 20 && step == 0) {
            step = 1;
            CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(mc.player,
                    mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get());
            mc.setScreen(screen);
            Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
            select.setAccessible(true);
            select.invoke(screen, BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(CreativeModeTabs.INVENTORY));
        }
        if (within >= 30 && step >= 1 && step <= 4 && mc.screen instanceof CreativeModeInventoryScreen screen) {
            int i = step - 1;
            step++;
            Slot target = null;
            for (Slot slot : screen.getMenu().slots) {
                if (slot.getContainerSlot() == 46 + i && !(slot.container instanceof net.minecraft.world.entity.player.Inventory)) target = slot;
            }
            // pick the piece up from "a creative tab" (creative carried items are client-side), then click the extra slot
            screen.getMenu().setCarried(ExtraArmorTour.helldivers(com.extraarmor.ExtraArmor.SLOTS[i]));
            Method click = CreativeModeInventoryScreen.class.getDeclaredMethod("slotClicked", Slot.class, int.class, int.class, ClickType.class);
            click.setAccessible(true);
            click.invoke(screen, target, target == null ? -1 : target.index, 0, ClickType.PICKUP);
            Slot real = mc.player.inventoryMenu.slots.get(46 + i);
            LOGGER.info("TOUR flow creative click extra slot {} (found {} {} idx {}) carried now {} | real slot {} mayPlace={} item={} invOpen={} creative={}",
                    i, target != null, target == null ? "-" : target.getClass().getSimpleName(), target == null ? -1 : target.index,
                    screen.getMenu().getCarried(), real.getClass().getSimpleName(),
                    real.mayPlace(ExtraArmorTour.helldivers(com.extraarmor.ExtraArmor.SLOTS[i])), real.getItem(), screen.isInventoryOpen(), mc.player.isCreative());
        }
        if (within >= 50 && step == 5) {
            step = 6;
            mc.setScreen(null);
        }
    }

    private static void survivalPlace(Minecraft mc, int within) {
        if (within >= 20 && step == 0) {
            step = 1;
            mc.setScreen(new InventoryScreen(mc.player));
        }
        if (within >= 30 && step >= 1 && step <= 4 && mc.screen instanceof InventoryScreen screen) {
            int i = step - 1;
            step++;
            int id = screen.getMenu().containerId;
            mc.gameMode.handleInventoryMouseClick(id, 9 + i, 0, ClickType.PICKUP, mc.player);
            mc.gameMode.handleInventoryMouseClick(id, 46 + i, 0, ClickType.PICKUP, mc.player);
        }
        if (within >= 50 && step == 5) {
            step = 6;
            mc.setScreen(null);
        }
    }

    private static void stratagemKeys(Minecraft mc, int within) throws ReflectiveOperationException {
        if (within < 40 || step != 0) return;
        step = 1;
        Class<?> keys = Class.forName("com.orbitalstrike.client.KeyBindings");
        Class<?> types = Class.forName("com.orbitalstrike.stratagem.StratagemType");
        Object first = types.getEnumConstants()[0];
        int[] code = (int[]) types.getMethod("getCode").invoke(first);
        String[] dirs = {"STRAT_UP", "STRAT_DOWN", "STRAT_LEFT", "STRAT_RIGHT"};
        press(keys, "STRATAGEM_MODE");
        for (int d : code) press(keys, dirs[d]);
        press(keys, "STRATAGEM_MODE");
        LOGGER.info("TOUR flow pressed G, {} arrows, G for {}", code.length, first);
    }

    private static void press(Class<?> keys, String field) throws ReflectiveOperationException {
        KeyMapping mapping = (KeyMapping) keys.getField(field).get(null);
        NeoForge.EVENT_BUS.post(new InputEvent.Key(mapping.getKey().getValue(), 0, GLFW.GLFW_PRESS, 0));
    }

    /** Clicks the ">" page button under the extra columns like a player would. */
    private static void nextPage(Minecraft mc, int within) {
        if (within < 60 || step != 0 || !(mc.screen instanceof InventoryScreen screen)) return;
        step = 1;
        int before = com.extraarmor.client.ExtraArmorClient.layout().page();
        screen.mouseClicked(screen.getGuiLeft() - 7, screen.getGuiTop() + 86 + 8, 0);
        var after = com.extraarmor.client.ExtraArmorClient.layout();
        boolean ok = before == 0 && after.page() == 1 && after.first() == after.perPage();
        LOGGER.info("TOUR CHECK {} client: clicking > shows page 2 (sets {}..{}) (got page {} -> {})", ok ? "PASS" : "FAIL",
                after.first() + 1, after.first() + after.count(), before + 1, after.page() + 1);
    }

    private static double cursorX, cursorY;

    private static void setMouse(Minecraft mc, double x, double y) {
        try {
            java.lang.reflect.Field fx = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos");
            java.lang.reflect.Field fy = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos");
            fx.setAccessible(true);
            fy.setAccessible(true);
            fx.setDouble(mc.mouseHandler, x);
            fy.setDouble(mc.mouseHandler, y);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("TOUR could not move the mouse", e);
        }
    }

    /** Clicks the Extra Armor button at its spot in the player preview, like a player would. */
    private static void clickToggle(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen, boolean creative) {
        screen.mouseClicked(screen.getGuiLeft() + (creative ? 80 : 33), screen.getGuiTop() + (creative ? 43 : 71), 0);
    }

    private static void buttonFlow(Minecraft mc, String name, int within) {
        if (within >= 15 && step == 0) {
            step = name.equals("button_back") ? 2 : 1; // button_back: the server already opened the Extra Armor menu
            LOGGER.info("TOUR CHECK {} client: button mode, vanilla menu keeps 46 slots (got {}, synced button mode {})",
                    mc.player.inventoryMenu.slots.size() == 46 && com.extraarmor.ExtraArmor.clientButtonMode ? "PASS" : "FAIL",
                    mc.player.inventoryMenu.slots.size(), com.extraarmor.ExtraArmor.clientButtonMode);
            if (!name.equals("button_back")) mc.setScreen(new InventoryScreen(mc.player));
        }
        if (name.equals("button_inventory")) return; // screenshot of the vanilla inventory with the button
        if (within >= 25 && step == 1 && mc.screen instanceof InventoryScreen screen) {
            step = 2;
            clickToggle(screen, false);
        }
        if (name.equals("button_place") && within >= 40 && step >= 2 && step <= 5 && mc.screen instanceof com.extraarmor.client.ExtraArmorScreen screen) {
            int i = step - 2;
            step++;
            int id = screen.getMenu().containerId;
            // inventory slot 9 + i is menu slot 4 + i; extra set 1 piece i is menu slot 41 + i
            mc.gameMode.handleInventoryMouseClick(id, 4 + i, 0, ClickType.PICKUP, mc.player);
            mc.gameMode.handleInventoryMouseClick(id, 41 + i, 0, ClickType.PICKUP, mc.player);
        }
        if (name.equals("button_back") && within >= 40 && step == 2 && mc.screen instanceof com.extraarmor.client.ExtraArmorScreen screen) {
            step = 3;
            // put the real cursor on the button, like a player clicking it
            double scale = mc.getWindow().getGuiScale();
            cursorX = (screen.getGuiLeft() + 33) * scale;
            cursorY = (screen.getGuiTop() + 71) * scale;
            GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), cursorX, cursorY);
            setMouse(mc, cursorX, cursorY);
            clickToggle(screen, false);
        }
        if (name.equals("button_back") && within >= 55 && step == 3) {
            step = 4;
            boolean ok = mc.screen instanceof InventoryScreen && mc.player.containerMenu == mc.player.inventoryMenu;
            LOGGER.info("TOUR CHECK {} client: the button in the Extra Armor screen goes back to the vanilla inventory (got {})",
                    ok ? "PASS" : "FAIL", mc.screen == null ? "no screen" : mc.screen.getClass().getSimpleName());
            double[] gx = new double[1], gy = new double[1];
            GLFW.glfwGetCursorPos(mc.getWindow().getWindow(), gx, gy);
            boolean kept = Math.abs(mc.mouseHandler.xpos() - cursorX) < 1 && Math.abs(mc.mouseHandler.ypos() - cursorY) < 1;
            LOGGER.info("TOUR CHECK {} client: going back keeps the cursor where it was (on the button {},{}; now {},{}; window {},{}; centre {},{})",
                    kept ? "PASS" : "FAIL", cursorX, cursorY, mc.mouseHandler.xpos(), mc.mouseHandler.ypos(), gx[0], gy[0],
                    mc.getWindow().getScreenWidth() / 2, mc.getWindow().getScreenHeight() / 2);
        }
    }

    /** buttonPosition = TOP_MIDDLE in extraarmor-client.toml: the button is clicked at its new spot. */
    private static void buttonMoved(Minecraft mc, int within) {
        if (within >= 15 && step == 0) {
            step = 1;
            com.extraarmor.client.ExtraArmorClientConfig.BUTTON_POSITION.set(com.extraarmor.client.ExtraArmorClientConfig.ButtonPosition.TOP_MIDDLE);
            mc.setScreen(new InventoryScreen(mc.player));
        }
        if (within >= 25 && step == 1 && mc.screen instanceof InventoryScreen screen) {
            step = 2;
            screen.mouseClicked(screen.getGuiLeft() + 51, screen.getGuiTop() + 15, 0); // top middle of the player preview
        }
        if (within >= 70 && step == 2) {
            step = 3;
            com.extraarmor.client.ExtraArmorClientConfig.BUTTON_POSITION.set(com.extraarmor.client.ExtraArmorClientConfig.ButtonPosition.BOTTOM_LEFT);
        }
    }

    /** The Open Extra Armor key, bound to K and pressed through the real keyboard handler. */
    private static void buttonKey(Minecraft mc, int within) {
        long window = mc.getWindow().getWindow();
        if (within >= 15 && step == 0) {
            step = 1;
            mc.setScreen(null);
            com.extraarmor.client.ExtraArmorClient.OPEN_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_K));
            net.minecraft.client.KeyMapping.resetMapping();
        }
        if (within >= 20 && step == 1) {
            step = 2;
            mc.keyboardHandler.keyPress(window, GLFW.GLFW_KEY_K, 0, GLFW.GLFW_PRESS, 0);
            mc.keyboardHandler.keyPress(window, GLFW.GLFW_KEY_K, 0, GLFW.GLFW_RELEASE, 0);
        }
        if (within >= 40 && step == 2 && mc.screen instanceof com.extraarmor.client.ExtraArmorScreen) {
            step = 3;
            mc.keyboardHandler.keyPress(window, GLFW.GLFW_KEY_K, 0, GLFW.GLFW_PRESS, 0);
            mc.keyboardHandler.keyPress(window, GLFW.GLFW_KEY_K, 0, GLFW.GLFW_RELEASE, 0);
        }
        if (within >= 55 && step == 3) {
            step = 4;
            LOGGER.info("TOUR CHECK {} client: pressing the key again in the Extra Armor screen goes back to the inventory (got {})",
                    mc.screen instanceof InventoryScreen ? "PASS" : "FAIL", mc.screen == null ? "no screen" : mc.screen.getClass().getSimpleName());
            com.extraarmor.client.ExtraArmorClient.OPEN_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
            net.minecraft.client.KeyMapping.resetMapping();
        }
    }

    /** Survival inventory: pick the normal helmet up (menu slot 5) and put it in inventory slot 9. */
    private static void reproSurvival(Minecraft mc, int within) {
        if (within >= 15 && step == 0) {
            step = 1;
            mc.setScreen(new InventoryScreen(mc.player));
        }
        if (within >= 30 && step == 1 && mc.screen instanceof InventoryScreen screen) {
            step = 2;
            mc.gameMode.handleInventoryMouseClick(screen.getMenu().containerId, 5, 0, ClickType.PICKUP, mc.player);
            mc.gameMode.handleInventoryMouseClick(screen.getMenu().containerId, 9, 0, ClickType.PICKUP, mc.player);
        }
    }

    /** Creative inventory tab: the same two clicks through the creative screen. */
    private static void reproCreative(Minecraft mc, int within) throws ReflectiveOperationException {
        if (within >= 15 && step == 0) {
            step = 1;
            openCreativeInventoryTab(mc);
        }
        if (within >= 30 && (step == 1 || step == 2) && mc.screen instanceof CreativeModeInventoryScreen screen) {
            Method click = CreativeModeInventoryScreen.class.getDeclaredMethod("slotClicked", Slot.class, int.class, int.class, ClickType.class);
            click.setAccessible(true);
            int inventoryIndex = step == 1 ? 39 : 9; // worn helmet, then (next tick) inventory slot 9
            step++;
            {
                Slot target = null;
                for (Slot slot : screen.getMenu().slots) {
                    // creative wraps the player's slots; a wrapper reports the wrapped slot's inventory index
                    if (slot.getContainerSlot() == inventoryIndex && slot.container instanceof net.minecraft.world.entity.player.Inventory) target = slot;
                }
                LOGGER.info("TOUR flow creative click inventory slot {} -> {}", inventoryIndex, target == null ? "not found" : target.getClass().getSimpleName());
                click.invoke(screen, target, -1, 0, ClickType.PICKUP);
            }
        }
    }

    /**
     * Creative, opened the way E does (InventoryScreen that turns into the creative screen): the button must
     * show on the inventory tab and hide on other tabs, also after reopening on the remembered inventory tab.
     */
    private static void reproTabs(Minecraft mc, int within) throws ReflectiveOperationException {
        if (within >= 15 && step == 0) {
            step = 1;
            mc.setScreen(new InventoryScreen(mc.player));
        }
        if (within >= 22 && step == 1 && mc.screen instanceof CreativeModeInventoryScreen screen) {
            step = 2;
            selectTab(screen, CreativeModeTabs.INVENTORY);
        }
        if (within >= 30 && step == 2 && mc.screen instanceof CreativeModeInventoryScreen screen) {
            step = 3;
            logButton(screen, true, "first open, inventory tab");
            mc.setScreen(null);
        }
        if (within >= 36 && step == 3) {
            step = 4;
            mc.setScreen(new InventoryScreen(mc.player)); // reopens on the remembered inventory tab
        }
        if (within >= 44 && step == 4 && mc.screen instanceof CreativeModeInventoryScreen screen) {
            step = 5;
            logButton(screen, true, "reopened on the inventory tab");
            selectTab(screen, CreativeModeTabs.BUILDING_BLOCKS);
        }
        if (within >= 60 && step == 5 && mc.screen instanceof CreativeModeInventoryScreen screen) {
            step = 6;
            logButton(screen, false, "then switched to Building Blocks");
        }
    }

    private static void selectTab(CreativeModeInventoryScreen screen, net.minecraft.resources.ResourceKey<CreativeModeTab> tab)
            throws ReflectiveOperationException {
        Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
        select.setAccessible(true);
        select.invoke(screen, BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(tab));
    }

    private static void logButton(CreativeModeInventoryScreen screen, boolean shouldShow, String when) {
        boolean shown = false;
        for (var child : screen.children()) {
            if (child instanceof net.minecraft.client.gui.components.ImageButton b && b.visible) shown = true;
        }
        LOGGER.info("TOUR CHECK {} client: creative, {}: Extra Armor button {} (visible={})", shown == shouldShow ? "PASS" : "FAIL",
                when, shouldShow ? "shows" : "hides", shown);
    }

    private static void openCreativeInventoryTab(Minecraft mc) throws ReflectiveOperationException {
        CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(mc.player,
                mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get());
        mc.setScreen(screen);
        Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
        select.setAccessible(true);
        select.invoke(screen, BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(CreativeModeTabs.INVENTORY));
    }

    /**
     * Cosmetic Armor Reworked state for the local player (hide everything / cosmetic pieces), then, after a
     * second of rendering, what this client thinks is worn: rendering must not move real armor around.
     */
    private static void looks(Minecraft mc, int within, boolean hide, String cosmetic, String normal, String extra) throws ReflectiveOperationException {
        if (within >= 15 && step == 0) {
            step = 1;
            com.extraarmor.client.ExtraArmorClientConfig.SHOW_ALL_ARMOR.set(stop.startsWith("looks_all"));
            Object manager = Class.forName("lain.mods.cos.impl.ModObjects").getField("invMan").get(null);
            Object cos = manager.getClass().getMethod("getCosArmorInventoryClient", java.util.UUID.class).invoke(manager, mc.player.getUUID());
            for (int i = 0; i < 4; i++) {
                cos.getClass().getMethod("setSkinArmor", int.class, boolean.class).invoke(cos, i, hide);
                cos.getClass().getMethod("setItem", int.class, net.minecraft.world.item.ItemStack.class).invoke(cos, i, ExtraArmorTour.looksPiece(cosmetic, 3 - i));
            }
        }
        if (within >= 45 && step == 1) {
            step = 2;
            var list = (com.extraarmor.ExtraArmorList) mc.player.getInventory().armor;
            boolean firstPerson = stop.endsWith("first_person"); // that mod leaves the normal slots swapped between hand frames
            boolean ok = true;
            StringBuilder got = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                var normalNow = list.normal(3 - i);
                var extraNow = com.extraarmor.ExtraArmor.inventory(mc.player).getStackInSlot(i);
                if (!firstPerson) ok &= normalNow.is(ExtraArmorTour.looksPiece(normal, i).getItem());
                ok &= extraNow.is(ExtraArmorTour.looksPiece(extra, i).getItem());
                got.append(normalNow.getItem()).append(" + ").append(extraNow.getItem()).append("; ");
            }
            LOGGER.info("TOUR CHECK {} client: {}: drawing the player leaves both armor sets where they are (normal + extra: {})",
                    ok ? "PASS" : "FAIL", stop, got);
        }
    }

    private static void buttonCreative(Minecraft mc, int within) throws ReflectiveOperationException {
        if (within >= 15 && step == 0) {
            step = 1;
            CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(mc.player,
                    mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get());
            mc.setScreen(screen);
            Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
            select.setAccessible(true);
            select.invoke(screen, BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(CreativeModeTabs.INVENTORY));
        }
        if (within >= 45 && step == 1 && mc.screen instanceof CreativeModeInventoryScreen screen) {
            step = 2;
            clickToggle(screen, true);
        }
    }

    /** The copied 1.4.0 world: show where the old armor is now (Extra Armor screen or the inventory column). */
    private static void updateScreen(Minecraft mc, int within) {
        if (within >= 20 && step == 0) {
            step = 1;
            mc.setScreen(new InventoryScreen(mc.player));
        }
        if (within >= 35 && step == 1 && com.extraarmor.ExtraArmor.clientButtonMode && mc.screen instanceof InventoryScreen screen) {
            step = 2;
            clickToggle(screen, false);
        }
    }

    private static void elytraGlide(Minecraft mc, int within) {
        if (within >= 25 && step == 0) {
            step = 1;
            mc.options.keyJump.setDown(true);
        } else if (step == 1) {
            step = 2;
            mc.options.keyJump.setDown(false);
        }
        if (within == 30 || within == 45 || within == 60) {
            LOGGER.info("TOUR flow elytra +{}: client fall flying={} y={} chest(normal)={}", within, mc.player.isFallFlying(),
                    String.format("%.1f", mc.player.getY()), mc.player.getItemBySlot(EquipmentSlot.CHEST));
        }
    }

    private ExtraArmorTourFlows() {}
}
