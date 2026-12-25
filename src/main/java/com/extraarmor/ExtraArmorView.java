package com.extraarmor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decides which armor column a piece of code sees, so other mods treat the extra column as worn
 * (set bonuses, "wear the full set and press G", armor checks of any style).
 * <p>
 * Minecraft, NeoForge and this mod keep seeing only the normal armor: the extra armor already gets its
 * stats, enchantments and rendering here, and showing it to vanilla too would count it twice.
 * Any other mod reading (or writing) an armor slot, however it gets there ({@code getItemBySlot},
 * {@code getArmorSlots}, {@code getInventory().armor}, {@code getArmor(i)}, {@code getItem(36..39)}),
 * is pointed at:
 * <ul>
 *   <li>the normal piece if it comes from the asking mod,</li>
 *   <li>else the first extra piece that comes from the asking mod (so a mod looking for its own set
 *       finds it, whichever column each piece is in),</li>
 *   <li>else the first extra piece if the normal slot is empty,</li>
 *   <li>else the normal piece, as without this mod.</li>
 * </ul>
 */
public final class ExtraArmorView {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    /** Code that keeps the vanilla view. */
    private static final String[] OWN_CODE = {"net.minecraft.", "com.mojang.", "net.neoforged.", "com.extraarmor."};
    /** Library frames between the asking code and the armor list (iterators, streams, collection helpers). */
    private static final String[] PLUMBING = {"java.", "javax.", "jdk.", "sun.", "kotlin.", "scala.", "com.google.common.",
            "it.unimi.", "org.apache.commons."};
    /** Vanilla methods that only hand the armor list or a slot of it on to whoever called them. */
    private static final Set<String> PASS_THROUGH = Set.of("getItemBySlot", "setItemSlot", "getArmor", "getItem", "setItem",
            "hasItemInSlot", "getArmorSlots", "getArmorAndBodyArmorSlots", "getAllSlots", "get", "set");
    /** item namespace -> module name of the mod jar that registered it ("" if unknown). */
    private static final Map<String, String> MODULES = new ConcurrentHashMap<>();

    /** Who is asking: null for Minecraft/NeoForge/this mod, otherwise the other mod's module (may be unnamed). */
    private record Asker(Module module) {
    }

    /**
     * Which column the code reading/writing this armor slot right now should get: -1 for the normal
     * armor, otherwise the extra set. Called only when at least one extra set has a piece there.
     */
    static int chooseSet(Player player, EquipmentSlot slot, ItemStack normal) {
        Asker asker = asker();
        if (asker == null) return -1;
        if (drawing && player.level().isClientSide()) {
            if (ExtraArmor.swapped(player, slot)) return -1; // a cosmetic mod decides this slot's look
            if (!showAll) return normal.isEmpty() ? firstWorn(player, slot) : -1; // same look rule as ExtraArmor.visible
        }
        if (ownedBy(normal, asker.module())) return -1;
        for (int set = 0; set < ExtraArmor.sets(player); set++) {
            if (ownedBy(ExtraArmor.get(player, slot, set), asker.module())) return set;
        }
        return normal.isEmpty() ? firstWorn(player, slot) : -1;
    }

    /** Client: a player is being drawn right now, and whether every armor set is drawn (render thread only). */
    private static boolean drawing, showAll;

    public static void startDrawing(boolean showAllArmor) {
        drawing = true;
        showAll = showAllArmor;
    }

    public static void stopDrawing() {
        drawing = false;
    }

    private static int firstWorn(Player player, EquipmentSlot slot) {
        for (int set = 0; set < ExtraArmor.sets(player); set++) {
            if (!ExtraArmor.get(player, slot, set).isEmpty()) return set;
        }
        return -1;
    }

    static boolean askedByOtherMod() {
        return asker() != null;
    }

    /** Class and method of the last other-mod code that was given the extra view on this thread (for logs). */
    private static final ThreadLocal<String> LAST_ASKER = ThreadLocal.withInitial(() -> "?");

    static String lastAskerName() {
        return LAST_ASKER.get();
    }

    private static Asker asker() {
        Optional<StackWalker.StackFrame> frame = WALKER.walk(frames -> frames.dropWhile(ExtraArmorView::isPlumbing).findFirst());
        if (frame.isEmpty()) return null;
        Class<?> cls = frame.get().getDeclaringClass();
        LAST_ASKER.set(cls.getName() + "." + frame.get().getMethodName());
        String name = cls.getName();
        for (String prefix : OWN_CODE) {
            if (name.startsWith(prefix)) {
                // other mods' mixin code is merged into vanilla classes under generated names (handler$..., wrapOperation$...)
                return isMergedMixinMethod(frame.get().getMethodName()) ? new Asker(null) : null;
            }
        }
        return new Asker(cls.getModule());
    }

    private static boolean isPlumbing(StackWalker.StackFrame frame) {
        Class<?> cls = frame.getDeclaringClass();
        String method = frame.getMethodName();
        if (cls == ExtraArmorView.class || cls == ExtraArmorList.class || method.contains("extraarmor$")) return true;
        String name = cls.getName();
        for (String prefix : PLUMBING) {
            if (name.startsWith(prefix)) return true;
        }
        boolean armorHolder = LivingEntity.class.isAssignableFrom(cls) || Inventory.class.isAssignableFrom(cls);
        return armorHolder && PASS_THROUGH.contains(method);
    }

    private static boolean isMergedMixinMethod(String method) {
        int dollar = method.indexOf('$');
        return dollar > 0 && !method.startsWith("lambda$") && !method.startsWith("access$") && !method.contains("extraarmor$");
    }

    /** Whether the item comes from the same mod (jar) as the asking code. */
    private static boolean ownedBy(ItemStack stack, Module module) {
        if (stack.isEmpty() || module == null || !module.isNamed()) return false;
        if (stack.getItem().getClass().getModule() == module) return true;
        String namespace = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
        return module.getName().equals(MODULES.computeIfAbsent(namespace, ExtraArmorView::moduleOf));
    }

    private static String moduleOf(String modId) {
        IModFileInfo file = ModList.get().getModFileById(modId);
        if (file == null) return "";
        try {
            return file.getFile().getSecureJar().name();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private ExtraArmorView() {}
}
