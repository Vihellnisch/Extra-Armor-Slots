package com.extraarmor.client;

import com.extraarmor.ExtraArmorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * BUTTON mode: looks like the vanilla inventory with the crafting area replaced by the title, plus the
 * extra armor columns (drawn and laid out by ExtraArmorClient, like in INVENTORY mode).
 */
public final class ExtraArmorScreen extends AbstractContainerScreen<ExtraArmorMenu> {
    private static final ResourceLocation INVENTORY = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final int BACKGROUND = 0xFFC6C6C6;

    public ExtraArmorScreen(ExtraArmorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.titleLabelX = 97;
    }

    public static void register(RegisterMenuScreensEvent event) {
        event.register(com.extraarmor.ExtraArmorMod.MENU.get(), ExtraArmorScreen::new);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(INVENTORY, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        graphics.fill(leftPos + 87, topPos + 6, leftPos + 172, topPos + 57, BACKGROUND); // no crafting grid here
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 26, topPos + 8, leftPos + 75, topPos + 78, 30,
                0.0625F, mouseX, mouseY, minecraft.player);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button) && !ExtraArmorClient.overPanel(mouseX, mouseY, left, top);
    }
}
