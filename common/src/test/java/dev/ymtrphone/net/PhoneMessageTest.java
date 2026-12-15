package dev.ymtrphone.net;

import dev.ymtrphone.core.LiveModels;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PhoneMessageTest {
    private static PhoneMessage roundTrip(PhoneMessage input) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        PhoneMessage.write(input, buf);
        PhoneMessage output = PhoneMessage.read(buf);
        assertEquals(0, buf.readableBytes(), "codec must consume exactly its own payload");
        return output;
    }

    @Test
    void everyEnvelopeRoundTrips() {
        assertEquals(new PhoneMessage.BalanceRequest(7), roundTrip(new PhoneMessage.BalanceRequest(7)));
        assertEquals(new PhoneMessage.TopupRequest(8, 3), roundTrip(new PhoneMessage.TopupRequest(8, 3)));
        assertEquals(new PhoneMessage.ArrivalsRequest(8, "minecraft:overworld", 42L),
                roundTrip(new PhoneMessage.ArrivalsRequest(8, "minecraft:overworld", 42L)));
        assertEquals(new PhoneMessage.TrainsRequest(9, "minecraft:overworld", 99L),
                roundTrip(new PhoneMessage.TrainsRequest(9, "minecraft:overworld", 99L)));
        assertEquals(new PhoneMessage.BalanceResponse(9, PhoneChannel.OK, -42),
                roundTrip(new PhoneMessage.BalanceResponse(9, PhoneChannel.OK, -42)));
        assertEquals(new PhoneMessage.TopupResponse(10, PhoneChannel.BALANCE_LIMIT, 8, 1),
                roundTrip(new PhoneMessage.TopupResponse(10, PhoneChannel.BALANCE_LIMIT, 8, 1)));
        assertEquals(new PhoneMessage.ArrivalsResponse(11, PhoneChannel.OK, "minecraft:overworld", 12L,
                        List.of(new LiveModels.Arrival(1L, "line", "终点", "1 站台", 0xff112233, -1, 4))),
                roundTrip(new PhoneMessage.ArrivalsResponse(11, PhoneChannel.OK, "minecraft:overworld", 12L,
                        List.of(new LiveModels.Arrival(1L, "line", "终点", "1 站台", 0xff112233, -1, 4)))));
        assertEquals(new PhoneMessage.TrainsResponse(12, PhoneChannel.UNAVAILABLE, "minecraft:overworld", 5L, List.of()),
                roundTrip(new PhoneMessage.TrainsResponse(12, PhoneChannel.UNAVAILABLE, "minecraft:overworld", 5L, List.of())));
        assertEquals(new PhoneMessage.TrainsResponse(13, PhoneChannel.OK, "minecraft:overworld", 5L,
                        List.of(new LiveModels.TrainInfo("金山", "1号线站台", 2, 1))),
                roundTrip(new PhoneMessage.TrainsResponse(13, PhoneChannel.OK, "minecraft:overworld", 5L,
                        List.of(new LiveModels.TrainInfo("金山", "1号线站台", 2, 1)))));
    }
}
