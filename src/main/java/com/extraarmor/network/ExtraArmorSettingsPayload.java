package com.extraarmor.network;

import com.extraarmor.ExtraArmor;
import com.extraarmor.ExtraArmorConfig;
import com.extraarmor.ExtraArmorMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.ConfigurationTask;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * Server to client while logging in (configuration phase): the slot location and number of sets.
 * The client needs the slot location before its player (and inventory menu) is created, because the
 * menu's slot count has to match the server's.
 */
public record ExtraArmorSettingsPayload(boolean buttonMode, int sets) implements CustomPacketPayload {
    public static final Type<ExtraArmorSettingsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExtraArmorMod.MODID, "settings"));
    public static final StreamCodec<ByteBuf, ExtraArmorSettingsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ExtraArmorSettingsPayload::buttonMode,
            ByteBufCodecs.VAR_INT, ExtraArmorSettingsPayload::sets,
            ExtraArmorSettingsPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").configurationToClient(TYPE, STREAM_CODEC, ExtraArmorSettingsPayload::handle);
    }

    public static void registerTask(RegisterConfigurationTasksEvent event) {
        event.register(new Task(event.getListener()));
    }

    private static void handle(ExtraArmorSettingsPayload payload, IPayloadContext context) {
        ExtraArmor.clientButtonMode = payload.buttonMode();
        ExtraArmor.clientSets = Math.max(1, Math.min(ExtraArmor.MAX_SETS, payload.sets()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Sends the settings and is done (like NeoForge's own config sync task). */
    private record Task(ServerConfigurationPacketListener listener) implements ICustomConfigurationTask {
        private static final ConfigurationTask.Type TYPE =
                new ConfigurationTask.Type(ResourceLocation.fromNamespaceAndPath(ExtraArmorMod.MODID, "settings").toString());

        @Override
        public void run(Consumer<CustomPacketPayload> sender) {
            sender.accept(new ExtraArmorSettingsPayload(ExtraArmorConfig.buttonMode(), ExtraArmorConfig.extraSets()));
            listener.finishCurrentTask(TYPE);
        }

        @Override
        public ConfigurationTask.Type type() {
            return TYPE;
        }
    }
}
