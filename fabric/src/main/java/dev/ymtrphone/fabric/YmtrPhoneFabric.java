package dev.ymtrphone.fabric;

import dev.ymtrphone.net.PhoneChannel;
import dev.ymtrphone.net.PhoneMessage;
import dev.ymtrphone.server.ServerHandler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;

public final class YmtrPhoneFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerPlayNetworking.registerGlobalReceiver(PhoneChannel.ID, (server, player, handler, buf, responseSender) -> {
            PhoneMessage message;
            try {
                message = PhoneMessage.read(buf);
            } catch (Throwable badPacket) {
                return;
            }
            server.execute(() -> {
                PhoneMessage response = ServerHandler.handle(player, message);
                if (response != null) {
                    FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
                    PhoneMessage.write(response, out);
                    ServerPlayNetworking.send(player, PhoneChannel.ID, out);
                }
            });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ServerHandler.forget(handler.player.getUUID()));
    }
}
