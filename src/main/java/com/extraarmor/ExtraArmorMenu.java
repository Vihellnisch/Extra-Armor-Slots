package com.extraarmor;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * BUTTON mode: the screen the inventory button opens. The vanilla inventory layout (armor, inventory,
 * hotbar, offhand; no crafting grid) plus every extra armor slot, so the vanilla inventory menu itself
 * never changes.
 */
public final class ExtraArmorMenu extends AbstractContainerMenu {
    static final int ARMOR_START = 0, INV_START = 4, HOTBAR_END = 40, OFFHAND = 40, EXTRA_START = 41;

    private final Player player;

    public ExtraArmorMenu(int id, Inventory inventory) {
        super(ExtraArmorMod.MENU.get(), id);
        this.player = inventory.player;
        for (int k = 0; k < 4; k++) addSlot(new NormalArmorSlot(inventory, ExtraArmor.SLOTS[k], 39 - k, 8, 8 + k * 18));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + (row + 1) * 9, 8 + col * 18, 84 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addSlot(new Slot(inventory, 40, 77, 62) {
            @Override
            public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
                player.onEquipItem(EquipmentSlot.OFFHAND, oldStack, newStack);
                super.setByPlayer(newStack, oldStack);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD);
            }
        });
        for (int i = 0; i < ExtraArmor.COUNT; i++) addSlot(new ExtraArmorSlot(player, i));
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    /** Same shift-click rules as the inventory: armor goes to the normal slot first, then the first free extra set. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < INV_START || index >= OFFHAND) {
            moved = moveItemStackTo(stack, INV_START, HOTBAR_END, false);
        } else {
            EquipmentSlot type = player.getEquipmentSlotForItem(stack);
            int armor = type.getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? ExtraArmor.index(type) : -1;
            int target = -1;
            if (armor >= 0 && !slots.get(ARMOR_START + armor).hasItem()) target = ARMOR_START + armor;
            for (int set = 0; armor >= 0 && target < 0 && set < ExtraArmor.sets(player); set++) {
                Slot extra = slots.get(EXTRA_START + ExtraArmor.index(set, type));
                if (!extra.hasItem() && extra.mayPlace(stack)) target = EXTRA_START + ExtraArmor.index(set, type);
            }
            if (target < 0 && type == EquipmentSlot.OFFHAND && !slots.get(OFFHAND).hasItem()) target = OFFHAND;
            if (target >= 0) {
                moved = moveItemStackTo(stack, target, target + 1, false);
            } else if (index < INV_START + 27) {
                moved = moveItemStackTo(stack, INV_START + 27, HOTBAR_END, false);
            } else {
                moved = moveItemStackTo(stack, INV_START, INV_START + 27, false);
            }
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY, original);
        else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }

    /** Vanilla's ArmorSlot is package-private; this is the same slot. */
    private static final class NormalArmorSlot extends Slot {
        private final Player owner;
        private final EquipmentSlot slot;

        NormalArmorSlot(Inventory inventory, EquipmentSlot slot, int index, int x, int y) {
            super(inventory, index, x, y);
            this.owner = inventory.player;
            this.slot = slot;
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            owner.onEquipItem(slot, oldStack, newStack);
            super.setByPlayer(newStack, oldStack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.canEquip(slot, owner);
        }

        @Override
        public boolean mayPickup(Player player) {
            ItemStack stack = getItem();
            if (!stack.isEmpty() && !player.isCreative() && EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {
                return false;
            }
            return super.mayPickup(player);
        }

        @Override
        public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            ResourceLocation icon = switch (slot) {
                case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
                case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
                case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
                default -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
            };
            return Pair.of(InventoryMenu.BLOCK_ATLAS, icon);
        }
    }
}
