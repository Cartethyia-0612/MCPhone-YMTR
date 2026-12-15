package dev.ymtrphone.forge;

import dev.ymtrphone.net.ClientState;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;

public final class ForgeClientBootstrap {
    private ForgeClientBootstrap() {}

    public static void init() {
        ClientState.setSender(message ->
                YmtrPhoneForge.CHANNEL.sendToServer(new ForgePhonePacket(message)));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientState.clear());
    }
}
