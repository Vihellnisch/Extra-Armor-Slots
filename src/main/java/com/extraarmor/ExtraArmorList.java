package com.extraarmor;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Replaces {@code Inventory.armor} (feet, legs, chest, head). Stores the normal armor exactly like
 * vanilla, but when another mod reads or writes a slot, {@link ExtraArmorView} may point it at one of
 * the extra sets instead. Every armor accessor (getItemBySlot, getArmorSlots, getArmor, getItem,
 * setItemSlot, direct field use) ends up here, so no mod can miss the extra column.
 */
public final class ExtraArmorList extends NonNullList<ItemStack> {
    private static final EquipmentSlot[] BY_INDEX = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private final Inventory inventory;
    /** Client: extra pieces handed to other mods as "the worn piece" of an empty normal slot (compared by identity). */
    private final Set<ItemStack> lent = Collections.newSetFromMap(new WeakHashMap<>());
    /** Client: the real normal piece while another mod shows something else in that slot, otherwise null. */
    private final ItemStack[] swappedFrom = new ItemStack[BY_INDEX.length];

    public ExtraArmorList(Inventory inventory) {
        super(Arrays.asList(emptyStacks()), ItemStack.EMPTY);
        this.inventory = inventory;
    }

    private static ItemStack[] emptyStacks() {
        ItemStack[] stacks = new ItemStack[BY_INDEX.length];
        Arrays.fill(stacks, ItemStack.EMPTY);
        return stacks;
    }

    /** The normal armor in that slot, never redirected. */
    public ItemStack normal(int index) {
        return super.get(index);
    }

    @Override
    public ItemStack get(int index) {
        ItemStack normal = super.get(index);
        if (!lent.isEmpty()) lent.remove(normal);
        int set = chosenSet(index, normal);
        if (set < 0) return normal;
        ItemStack extra = ExtraArmor.get(inventory.player, BY_INDEX[index], set);
        if (normal.isEmpty() && isClient()) lent.add(extra);
        return extra;
    }

    @Override
    public ItemStack set(int index, ItemStack stack) {
        if (isClient()) return setOnClient(index, stack);
        int set = chosenSet(index, super.get(index));
        if (set < 0) return super.set(index, stack);
        ExtraArmorInventory extra = ExtraArmor.inventory(inventory.player);
        int slot = ExtraArmor.index(set, BY_INDEX[index]);
        ItemStack old = extra.getStackInSlot(slot);
        if (stack.isEmpty()) {
            // Another mod emptied the slot it sees. Never delete extra armor for that: some mods clear armor
            // slots every tick, which would wipe one extra set after another. The server checks next tick
            // whether the piece really moved (into the inventory or onto the cursor) and only then lets it go.
            extra.markCleared(slot, inventory.player, ExtraArmorView.lastAskerName());
            return old;
        }
        extra.setStackInSlot(slot, stack);
        return old;
    }

    /**
     * Cosmetic armor mods swap the client's armor list while a player is drawn and put the old pieces back
     * after. Those writes never touch the extra armor (the server decides that): a cosmetic piece goes into
     * the normal slot, and an extra piece "put back" means the normal slot was empty.
     */
    private ItemStack setOnClient(int index, ItemStack stack) {
        if (!ExtraArmorView.askedByOtherMod()) {
            lent.remove(stack);
            swappedFrom[index] = null;
            return super.set(index, stack);
        }
        ItemStack normal = super.get(index);
        boolean hasExtra = !ExtraArmor.first(inventory.player, BY_INDEX[index]).isEmpty();
        if (hasExtra && !normal.isEmpty() && swappedFrom[index] == null) {
            int set = chosenSet(index, normal);
            // it was shown its own extra piece over someone else's normal piece: leave both alone
            if (set >= 0) return ExtraArmor.get(inventory.player, BY_INDEX[index], set);
        }
        if (lent.contains(stack)) {
            swappedFrom[index] = null;
            return super.set(index, ItemStack.EMPTY);
        }
        if (stack == swappedFrom[index]) {
            swappedFrom[index] = null;
        } else if (swappedFrom[index] == null && (stack != normal || stack.isEmpty() && hasExtra)) {
            swappedFrom[index] = normal;
        }
        return super.set(index, stack);
    }

    private boolean isClient() {
        return inventory.player != null && inventory.player.level().isClientSide();
    }

    /** Client: whether another mod shows something else in this slot (or hides it) right now. */
    boolean swapped(EquipmentSlot slot) {
        return swappedFrom[slot.getIndex()] != null;
    }

    /** Client: a player was just drawn completely, so every swap is over. */
    public void endSwaps() {
        Arrays.fill(swappedFrom, null);
    }

    /** -1 for the normal armor, else which extra set the current caller sees in this slot. */
    private int chosenSet(int index, ItemStack normal) {
        Player player = inventory.player;
        if (player == null || index < 0 || index >= BY_INDEX.length) return -1;
        if (ExtraArmor.first(player, BY_INDEX[index]).isEmpty()) return -1;
        return ExtraArmorView.chooseSet(player, BY_INDEX[index], normal);
    }
}
