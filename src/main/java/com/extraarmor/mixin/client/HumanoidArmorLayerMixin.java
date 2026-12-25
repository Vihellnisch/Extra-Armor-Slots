package com.extraarmor.mixin.client;

import com.extraarmor.ExtraArmor;
import com.extraarmor.client.ExtraArmorClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Armor pieces render from the extra column when the normal slot is empty (normal armor wins when both are worn). */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {

    @ModifyExpressionValue(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack extraarmor$showExtraArmor(ItemStack worn, @Local(argsOnly = true) LivingEntity entity, @Local(argsOnly = true) EquipmentSlot slot) {
        return extraarmor$drawNow != null ? extraarmor$drawNow : ExtraArmor.visible(entity, slot, worn);
    }

    /** showAllArmor: the extra piece being drawn right now, instead of the visible one. */
    @Unique
    private static ItemStack extraarmor$drawNow;

    @Shadow
    private void renderArmorPiece(PoseStack pose, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<?> model,
                                  float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Shadow
    private HumanoidModel<?> getArmorModel(EquipmentSlot slot) {
        return null;
    }

    /**
     * With showAllArmor on, the pieces the normal look rule leaves out are drawn first, so the normal armor
     * ends up on top where shapes match. Slots a cosmetic armor mod has taken over are left to it.
     */
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
    private void extraarmor$drawAllSets(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                                        float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !ExtraArmorClientConfig.showAllArmor()) return;
        for (EquipmentSlot slot : ExtraArmor.SLOTS) {
            if (ExtraArmor.swapped(player, slot)) continue;
            ItemStack visible = ExtraArmor.visible(player, slot, player.getItemBySlot(slot));
            for (int set = ExtraArmor.sets(player) - 1; set >= 0; set--) {
                ItemStack extra = ExtraArmor.get(player, slot, set);
                if (extra.isEmpty() || extra == visible) continue;
                extraarmor$drawNow = extra;
                try {
                    renderArmorPiece(pose, buffers, entity, slot, light, getArmorModel(slot), limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
                } finally {
                    extraarmor$drawNow = null;
                }
            }
        }
    }
}
