package com.extraarmor.network;

import com.extraarmor.ExtraArmor;
import com.extraarmor.ExtraArmorMenu;
import com.extraarmor.ExtraArmorMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the inventory button was clicked, open the Extra Armor screen (BUTTON mode only). */
public record OpenExtraArmorPayload() implements CustomPacketPayload {
    public static final OpenExtraArmorPayload INSTANCE = new OpenExtraArmorPayload();
    public static final Type<OpenExtraArmorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExtraArmorMod.MODID, "open"));
    public static final StreamCodec<ByteBuf, OpenExtraArmorPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToServer(TYPE, STREAM_CODEC, OpenExtraArmorPayload::handle);
    }

    private static void handle(OpenExtraArmorPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !ExtraArmor.buttonMode(player)) return;
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ExtraArmorMenu(id, inventory),
                Component.translatable("container.extraarmor.extra_armor")));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
