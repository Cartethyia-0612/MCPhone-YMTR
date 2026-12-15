package dev.ymtrphone.fabric;

import dev.ymtrphone.net.ClientState;
import dev.ymtrphone.net.PhoneChannel;
import dev.ymtrphone.net.PhoneMessage;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;

public final class YmtrPhoneFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientState.setSender(message -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            PhoneMessage.write(message, buf);
            ClientPlayNetworking.send(PhoneChannel.ID, buf);
        });
        ClientPlayNetworking.registerGlobalReceiver(PhoneChannel.ID, (client, handler, buf, responseSender) -> {
            PhoneMessage message;
            try {
                message = PhoneMessage.read(buf);
            } catch (Throwable badPacket) {
                return;
            }
            client.execute(() -> ClientState.handle(message));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientState::clear));
    }
}
