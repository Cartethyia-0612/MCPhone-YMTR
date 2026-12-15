package dev.ymtrphone.forge;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod("ymtrphone")
public final class YmtrPhoneForge {
    private static final String NETWORK_VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("ymtrphone", "main"),
            () -> NETWORK_VERSION,
            NETWORK_VERSION::equals,
            NETWORK_VERSION::equals);

    public YmtrPhoneForge() {
        ForgePhoneTransport.register(CHANNEL);
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> ForgeClientBootstrap::init);
    }
}
