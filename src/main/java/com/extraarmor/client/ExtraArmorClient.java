package com.extraarmor.client;

import com.extraarmor.ExtraArmor;
import com.extraarmor.ExtraArmorMod;
import com.extraarmor.ExtraArmorList;
import com.extraarmor.ExtraArmorSlot;
import com.extraarmor.ExtraArmorView;
import com.extraarmor.mixin.client.SlotAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.extraarmor.network.OpenExtraArmorPayload;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the extra armor columns: strips of inventory background growing out of the inventory's left
 * edge, set 1 right next to the vanilla armor column, set 2 left of it, and so on (pieces built from
 * the vanilla texture by generate_panel.py). When the screen is too narrow for every set, the columns
 * are shown a page at a time with arrow buttons under the panel.
 */
@EventBusSubscriber(modid = ExtraArmorMod.MODID, value = Dist.CLIENT)
public final class ExtraArmorClient {
    private static final ResourceLocation PANEL =
            ResourceLocation.fromNamespaceAndPath(ExtraArmorMod.MODID, "textures/gui/extra_armor_panel.png");
    /** Texture pieces: left edge (7 px), a middle column (18 px), the column that joins the inventory (18 px). */
    private static final int EDGE = 7, COLUMN = 18, U_MIDDLE = 7, U_JOIN = 25, HEIGHT = 86;

    /** Which sets are on screen: sets [first, first + count), page {@code page} of {@code pages}. */
    public record Layout(int perPage, int page, int pages, int first, int count) {
        boolean shows(int set) {
            return set >= first && set < first + count;
        }

        int width() {
            return EDGE + COLUMN * count;
        }
    }

    private static int page;
    private static Layout layout = new Layout(1, 0, 1, 0, 1);
    private static final List<Button> buttons = new ArrayList<>();

    static {
        ExtraArmorSlot.shownOnClient = set -> layout.shows(set);
    }

    public static Layout layout() {
        return layout;
    }

    private static final WidgetSprites TOGGLE_SPRITES = new WidgetSprites(
            ResourceLocation.fromNamespaceAndPath(ExtraArmorMod.MODID, "button/extra_armor"),
            ResourceLocation.fromNamespaceAndPath(ExtraArmorMod.MODID, "button/extra_armor_highlighted"));
    /** BUTTON mode: the button in the player preview that opens (or leaves) the Extra Armor screen. */
    private static ImageButton toggle;

    /** Whether this screen shows the extra columns right now (not while the recipe book covers them). */
    public static boolean showsPanel(Screen screen) {
        if (screen instanceof ExtraArmorScreen) return true;
        if (ExtraArmor.clientButtonMode) return false;
        if (screen instanceof InventoryScreen inventory) return !inventory.getRecipeBookComponent().isVisible();
        if (screen instanceof CreativeModeInventoryScreen creative) return creative.isInventoryOpen();
        return false;
    }

    private static boolean hasToggle(Screen screen) {
        return ExtraArmor.clientButtonMode && (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen
                || screen instanceof ExtraArmorScreen);
    }

    /**
     * Inside the player preview box at the spot picked in extraarmor-client.toml (bottom-left by default,
     * away from where Curios puts its button), plus the fine-tune offsets.
     */
    private static void placeToggle(AbstractContainerScreen<?> screen, ImageButton toggle) {
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        // preview box inner area: survival / Extra Armor screen x 27..74, y 9..77; creative x 74..104, y 7..48
        int left = creative ? 74 : 27, right = creative ? 93 : 63, top = creative ? 7 : 9, bottom = creative ? 37 : 65;
        ExtraArmorClientConfig.ButtonPosition pos = ExtraArmorClientConfig.position();
        int x = switch (pos) {
            case BOTTOM_LEFT, TOP_LEFT -> left;
            case BOTTOM_MIDDLE, TOP_MIDDLE -> (left + right) / 2;
            default -> right;
        };
        int y = pos.name().startsWith("TOP") ? top : bottom;
        toggle.setX(screen.getGuiLeft() + x + ExtraArmorClientConfig.offsetX());
        toggle.setY(screen.getGuiTop() + y + ExtraArmorClientConfig.offsetY());
        toggle.visible = ExtraArmorClientConfig.showButton() && (!(screen instanceof CreativeModeInventoryScreen c) || c.isInventoryOpen());
    }

    /** The Open Extra Armor key: opens it from the world or the inventory, and goes back from the Extra Armor screen. */
    public static final KeyMapping OPEN_KEY = new KeyMapping("key.extraarmor.open", GLFW.GLFW_KEY_UNKNOWN, "key.categories.extraarmor");

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_KEY);
    }

    /** While a player is drawn, other mods' armor layers follow the same look rule as vanilla's (ExtraArmorView). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDrawStart(RenderPlayerEvent.Pre event) {
        ExtraArmorView.startDrawing(ExtraArmorClientConfig.showAllArmor());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onPlayerDrawCanceled(RenderPlayerEvent.Pre event) {
        if (event.isCanceled()) ExtraArmorView.stopDrawing();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDrawEnd(RenderPlayerEvent.Post event) {
        ExtraArmorView.stopDrawing();
        if (event.getEntity().getInventory().armor instanceof ExtraArmorList list) list.endSwaps();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN_KEY.consumeClick()) {
            if (mc.player == null || mc.screen != null) continue;
            if (ExtraArmor.clientButtonMode) PacketDistributor.sendToServer(OpenExtraArmorPayload.INSTANCE);
            else mc.setScreen(new InventoryScreen(mc.player)); // INVENTORY mode: the columns are in the inventory
        }
    }

    @SubscribeEvent
    public static void onScreenKey(ScreenEvent.KeyPressed.Pre event) {
        if (!ExtraArmor.clientButtonMode || OPEN_KEY.isUnbound() || !OPEN_KEY.matches(event.getKeyCode(), event.getScanCode())) return;
        Screen screen = event.getScreen();
        if (screen instanceof CreativeModeInventoryScreen creative && !creative.isInventoryOpen()) return; // typing in the search box
        if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen || screen instanceof ExtraArmorScreen) {
            pressToggle(screen);
            event.setCanceled(true);
        }
    }

    private static void pressToggle(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        if (screen instanceof ExtraArmorScreen) {
            // Not closeContainer(): that drops to the world for a moment, which grabs and recenters the mouse.
            // Close the menu on the server and switch screens directly so the cursor stays where it was.
            mc.player.connection.send(new ServerboundContainerClosePacket(mc.player.containerMenu.containerId));
            mc.setScreen(new InventoryScreen(mc.player));
            mc.player.containerMenu = mc.player.inventoryMenu;
        } else {
            PacketDistributor.sendToServer(OpenExtraArmorPayload.INSTANCE);
        }
    }

    /** Whether the mouse is over the part of the panel outside the inventory's own rectangle. */
    public static boolean overPanel(double mouseX, double mouseY, int left, int top) {
        return mouseX >= left - COLUMN * layout.count() && mouseX < left && mouseY >= top && mouseY < top + HEIGHT;
    }

    private static Layout computeLayout(int guiLeft) {
        int sets = ExtraArmor.clientSets;
        int perPage = Math.max(1, Math.min(sets, (guiLeft - EDGE - 2) / COLUMN));
        int pages = (sets + perPage - 1) / perPage;
        page = Math.max(0, Math.min(page, pages - 1));
        int first = page * perPage;
        return new Layout(perPage, page, pages, first, Math.min(perPage, sets - first));
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        // In creative, InventoryScreen.init() swaps itself for the creative screen, whose Init.Post fires first;
        // the stale InventoryScreen's Init.Post comes after and must not take over the button.
        if (event.getScreen() != Minecraft.getInstance().screen) return;
        buttons.clear();
        toggle = null;
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        if (!(screen instanceof InventoryScreen) && !(screen instanceof CreativeModeInventoryScreen) && !(screen instanceof ExtraArmorScreen)) return;
        if (hasToggle(screen)) {
            toggle = new ImageButton(0, 0, 12, 12, TOGGLE_SPRITES, b -> pressToggle(screen));
            toggle.setTooltip(Tooltip.create(Component.translatable(screen instanceof ExtraArmorScreen
                    ? "button.extraarmor.back" : "button.extraarmor.open")));
            placeToggle(screen, toggle);
            event.addListener(toggle);
        }
        layout = computeLayout(screen.getGuiLeft());
        int y = screen.getGuiTop() + HEIGHT + 2;
        Button back = Button.builder(Component.literal("<"), b -> turn(screen, -1)).bounds(screen.getGuiLeft() - 26, y, 12, 12).build();
        Button next = Button.builder(Component.literal(">"), b -> turn(screen, 1)).bounds(screen.getGuiLeft() - 13, y, 12, 12).build();
        buttons.add(back);
        buttons.add(next);
        event.addListener(back);
        event.addListener(next);
    }

    private static void turn(AbstractContainerScreen<?> screen, int by) {
        Layout now = computeLayout(screen.getGuiLeft());
        page = (page + by + now.pages()) % now.pages();
        layout = computeLayout(screen.getGuiLeft());
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onScreenRender(ScreenEvent.Render.Pre event) {
        Screen screen = event.getScreen();
        ExtraArmorSlot.hiddenOnClient = screen instanceof InventoryScreen && !showsPanel(screen);
        if (!(screen instanceof AbstractContainerScreen<?> container)) return;
        layout = computeLayout(container.getGuiLeft());
        boolean paging = showsPanel(screen) && layout.pages() > 1;
        for (Button button : buttons) button.visible = paging;
        if (toggle != null) placeToggle(container, toggle);
        placeSlots(container);
    }

    /** Moves each extra slot of the shown page into its column (client-side positions only). */
    private static void placeSlots(AbstractContainerScreen<?> screen) {
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        for (Slot slot : screen.getMenu().slots) {
            int index;
            if (slot instanceof ExtraArmorSlot extra) index = extra.getContainerSlot();
            else if (creative && slot.getContainerSlot() >= 46 && !(slot.container instanceof net.minecraft.world.entity.player.Inventory)
                    && slot.getContainerSlot() < 46 + ExtraArmor.COUNT) index = slot.getContainerSlot() - 46;
            else continue;
            int set = index / ExtraArmor.SLOTS.length, piece = index % ExtraArmor.SLOTS.length;
            int column = layout.shows(set) ? set - layout.first() : set;
            ((SlotAccessor) slot).extraarmor$setX(ExtraArmorSlot.X - COLUMN * column);
            ((SlotAccessor) slot).extraarmor$setY(8 + piece * 18);
        }
    }

    @SubscribeEvent
    public static void onBackground(ContainerScreenEvent.Render.Background event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        // Spot and visibility every frame (hidden on other creative tabs). This event comes from the screen's
        // own render and can't be cancelled, unlike ScreenEvent.Render.Pre, which some mods cancel.
        if (toggle != null) placeToggle(screen, toggle);
        if (!showsPanel(screen)) return;
        GuiGraphics g = event.getGuiGraphics();
        int left = screen.getGuiLeft(), top = screen.getGuiTop();
        int x = left - COLUMN * layout.count();
        g.blit(PANEL, x, top, 0, 0, EDGE, HEIGHT, 64, 128);
        for (int column = layout.count() - 1; column >= 0; column--) {
            int u = column == 0 ? U_JOIN : U_MIDDLE;
            g.blit(PANEL, left - COLUMN * (column + 1) + EDGE, top, u, 0, COLUMN, HEIGHT, 64, 128);
        }
        if (layout.pages() > 1) {
            String label = (layout.page() + 1) + "/" + layout.pages();
            var font = Minecraft.getInstance().font;
            g.drawString(font, label, left - 28 - font.width(label), top + HEIGHT + 4, 0xFFFFFF, true);
        }
    }

    private ExtraArmorClient() {}
}
