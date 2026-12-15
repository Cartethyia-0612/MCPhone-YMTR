package dev.ymtrphone.net;

import dev.ymtrphone.core.LiveModels;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public sealed interface PhoneMessage permits
        PhoneMessage.BalanceRequest, PhoneMessage.TopupRequest,
        PhoneMessage.ArrivalsRequest, PhoneMessage.TrainsRequest,
        PhoneMessage.BalanceResponse, PhoneMessage.TopupResponse,
        PhoneMessage.ArrivalsResponse, PhoneMessage.TrainsResponse {
    int MAX_ENTRIES = 32;
    int MAX_TEXT = 160;

    record BalanceRequest(long requestId) implements PhoneMessage {}
    record TopupRequest(long requestId, int packageIndex) implements PhoneMessage {}
    record ArrivalsRequest(long requestId, String dimension, long stationId) implements PhoneMessage {}
    record TrainsRequest(long requestId, String dimension, long routeId) implements PhoneMessage {}

    record BalanceResponse(long requestId, int code, int balance) implements PhoneMessage {}
    record TopupResponse(long requestId, int code, int balance, int spent) implements PhoneMessage {}
    record ArrivalsResponse(long requestId, int code, String dimension, long stationId,
                            List<LiveModels.Arrival> arrivals) implements PhoneMessage {}
    record TrainsResponse(long requestId, int code, String dimension, long routeId,
                          List<LiveModels.TrainInfo> trains) implements PhoneMessage {}

    static void write(PhoneMessage message, FriendlyByteBuf buf) {
        if (message instanceof BalanceRequest m) {
            buf.writeByte(1);
            buf.writeLong(m.requestId());
        } else if (message instanceof TopupRequest m) {
            buf.writeByte(2);
            buf.writeLong(m.requestId());
            buf.writeVarInt(m.packageIndex());
        } else if (message instanceof ArrivalsRequest m) {
            buf.writeByte(3);
            buf.writeLong(m.requestId());
            buf.writeUtf(m.dimension(), MAX_TEXT);
            buf.writeLong(m.stationId());
        } else if (message instanceof TrainsRequest m) {
            buf.writeByte(4);
            buf.writeLong(m.requestId());
            buf.writeUtf(m.dimension(), MAX_TEXT);
            buf.writeLong(m.routeId());
        } else if (message instanceof BalanceResponse m) {
            buf.writeByte(11);
            buf.writeLong(m.requestId());
            buf.writeByte(m.code());
            buf.writeInt(m.balance());
        } else if (message instanceof TopupResponse m) {
            buf.writeByte(12);
            buf.writeLong(m.requestId());
            buf.writeByte(m.code());
            buf.writeInt(m.balance());
            buf.writeInt(m.spent());
        } else if (message instanceof ArrivalsResponse m) {
            buf.writeByte(13);
            buf.writeLong(m.requestId());
            buf.writeByte(m.code());
            buf.writeUtf(m.dimension(), MAX_TEXT);
            buf.writeLong(m.stationId());
            int size = Math.min(m.arrivals().size(), MAX_ENTRIES);
            buf.writeVarInt(size);
            for (int i = 0; i < size; i++) {
                LiveModels.Arrival a = m.arrivals().get(i);
                buf.writeLong(a.routeId());
                buf.writeUtf(a.routeName(), MAX_TEXT);
                buf.writeUtf(a.destination(), MAX_TEXT);
                buf.writeUtf(a.platformName(), MAX_TEXT);
                buf.writeInt(a.color());
                buf.writeVarInt(a.etaSeconds());
                buf.writeVarInt(a.cars());
            }
        } else if (message instanceof TrainsResponse m) {
            buf.writeByte(14);
            buf.writeLong(m.requestId());
            buf.writeByte(m.code());
            buf.writeUtf(m.dimension(), MAX_TEXT);
            buf.writeLong(m.routeId());
            int size = Math.min(m.trains().size(), MAX_ENTRIES);
            buf.writeVarInt(size);
            for (int i = 0; i < size; i++) {
                LiveModels.TrainInfo t = m.trains().get(i);
                buf.writeUtf(t.nextStation(), MAX_TEXT);
                buf.writeUtf(t.nextPlatform(), MAX_TEXT);
                buf.writeVarInt(t.cars());
                buf.writeByte(t.state());
            }
        } else {
            throw new IllegalArgumentException("Unknown message");
        }
    }

    static PhoneMessage read(FriendlyByteBuf buf) {
        int type = buf.readUnsignedByte();
        long requestId = buf.readLong();
        return switch (type) {
            case 1 -> new BalanceRequest(requestId);
            case 2 -> new TopupRequest(requestId, checkedIndex(buf.readVarInt()));
            case 3 -> new ArrivalsRequest(requestId, buf.readUtf(MAX_TEXT), buf.readLong());
            case 4 -> new TrainsRequest(requestId, buf.readUtf(MAX_TEXT), buf.readLong());
            case 11 -> new BalanceResponse(requestId, buf.readUnsignedByte(), buf.readInt());
            case 12 -> new TopupResponse(requestId, buf.readUnsignedByte(), buf.readInt(), buf.readInt());
            case 13 -> {
                int code = buf.readUnsignedByte();
                String dimension = buf.readUtf(MAX_TEXT);
                long stationId = buf.readLong();
                int size = boundedCount(buf.readVarInt());
                List<LiveModels.Arrival> list = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    list.add(new LiveModels.Arrival(buf.readLong(), buf.readUtf(MAX_TEXT),
                            buf.readUtf(MAX_TEXT), buf.readUtf(MAX_TEXT), buf.readInt(),
                            buf.readVarInt(), buf.readVarInt()));
                }
                yield new ArrivalsResponse(requestId, code, dimension, stationId, List.copyOf(list));
            }
            case 14 -> {
                int code = buf.readUnsignedByte();
                String dimension = buf.readUtf(MAX_TEXT);
                long routeId = buf.readLong();
                int size = boundedCount(buf.readVarInt());
                List<LiveModels.TrainInfo> list = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    list.add(new LiveModels.TrainInfo(buf.readUtf(MAX_TEXT), buf.readUtf(MAX_TEXT),
                            buf.readVarInt(), buf.readUnsignedByte()));
                }
                yield new TrainsResponse(requestId, code, dimension, routeId, List.copyOf(list));
            }
            default -> throw new IllegalArgumentException("Unknown phone message type " + type);
        };
    }

    private static int checkedIndex(int index) {
        if (index < 0 || index > 9) {
            throw new IllegalArgumentException("Top-up index out of range");
        }
        return index;
    }

    private static int boundedCount(int count) {
        if (count < 0 || count > MAX_ENTRIES) {
            throw new IllegalArgumentException("Too many entries");
        }
        return count;
    }
}
