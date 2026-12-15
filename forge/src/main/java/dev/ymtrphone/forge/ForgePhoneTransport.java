package dev.ymtrphone.forge;

import dev.ymtrphone.net.ClientState;
import dev.ymtrphone.net.PhoneMessage;
import dev.ymtrphone.server.ServerHandler;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Registers the Forge transport and wires the concrete envelope to the shared handlers. */
final class ForgePhoneTransport {
    private ForgePhoneTransport() {}

    static void register(SimpleChannel channel) {
        channel.messageBuilder(ForgePhonePacket.class, 0)
                .encoder((packet, buf) -> PhoneMessage.write(packet.message(), buf))
                .decoder(buf -> new ForgePhonePacket(PhoneMessage.read(buf)))
                .consumerMainThread((packet, context) -> {
                    PhoneMessage message = packet.message();
                    if (context.get().getDirection().getReceptionSide().isServer()) {
                        var player = context.get().getSender();
                        if (player == null) return;
                        PhoneMessage response = ServerHandler.handle(player, message);
                        if (response != null) {
                            channel.send(PacketDistributor.PLAYER.with(() -> player),
                                    new ForgePhonePacket(response));
                        }
                    } else {
                        ClientState.handle(message);
                    }
                })
                .add();
    }
}
