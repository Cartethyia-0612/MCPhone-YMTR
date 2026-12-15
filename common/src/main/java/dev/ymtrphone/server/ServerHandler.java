package dev.ymtrphone.server;

import dev.ymtrphone.core.LiveModels;
import dev.ymtrphone.core.TopupPackages;
import dev.ymtrphone.net.PhoneChannel;
import dev.ymtrphone.net.PhoneMessage;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side request handling shared by both loaders. The loader must call this on the
 * server thread and send the returned message, if any, back to the authenticated player.
 */
public final class ServerHandler {
    private static final Logger LOG = LoggerFactory.getLogger("ymtrphone");
    private static final Map<UUID, LinkedHashMap<Long, PhoneMessage.TopupResponse>> RECENT_TOPUPS = new HashMap<>();
    private static final Map<UUID, Long> LAST_TOPUP_AT = new HashMap<>();

    private ServerHandler() {}

    public static PhoneMessage handle(ServerPlayer player, PhoneMessage message) {
        try {
            if (message instanceof PhoneMessage.BalanceRequest request) {
                int balance = YmtrBalanceBridge.read(player);
                return new PhoneMessage.BalanceResponse(request.requestId(), PhoneChannel.OK, balance);
            }
            if (message instanceof PhoneMessage.TopupRequest request) {
                return topup(player, request);
            }
            if (message instanceof PhoneMessage.ArrivalsRequest request) {
                List<LiveModels.Arrival> arrivals = YmtrLiveBridge.arrivals(player, request.dimension(), request.stationId());
                return new PhoneMessage.ArrivalsResponse(request.requestId(),
                        arrivals == null ? PhoneChannel.UNAVAILABLE : PhoneChannel.OK,
                        request.dimension(), request.stationId(), arrivals == null ? List.of() : arrivals);
            }
            if (message instanceof PhoneMessage.TrainsRequest request) {
                List<LiveModels.TrainInfo> trains = YmtrLiveBridge.trains(player, request.dimension(), request.routeId());
                return new PhoneMessage.TrainsResponse(request.requestId(),
                        trains == null ? PhoneChannel.UNAVAILABLE : PhoneChannel.OK,
                        request.dimension(), request.routeId(), trains == null ? List.of() : trains);
            }
        } catch (Throwable error) {
            LOG.warn("Transit service request failed: {}", error.getClass().getSimpleName());
            if (message instanceof PhoneMessage.BalanceRequest request) {
                return new PhoneMessage.BalanceResponse(request.requestId(), PhoneChannel.UNAVAILABLE, 0);
            }
            if (message instanceof PhoneMessage.TopupRequest request) {
                return new PhoneMessage.TopupResponse(request.requestId(), PhoneChannel.UNAVAILABLE, 0, 0);
            }
            if (message instanceof PhoneMessage.ArrivalsRequest request) {
                return new PhoneMessage.ArrivalsResponse(request.requestId(), PhoneChannel.UNAVAILABLE,
                        request.dimension(), request.stationId(), List.of());
            }
            if (message instanceof PhoneMessage.TrainsRequest request) {
                return new PhoneMessage.TrainsResponse(request.requestId(), PhoneChannel.UNAVAILABLE,
                        request.dimension(), request.routeId(), List.of());
            }
        }
        return null;
    }

    private static PhoneMessage.TopupResponse topup(ServerPlayer player, PhoneMessage.TopupRequest request) {
        UUID uuid = player.getUUID();
        LinkedHashMap<Long, PhoneMessage.TopupResponse> recent = RECENT_TOPUPS.computeIfAbsent(uuid, ignored -> new LinkedHashMap<>(8, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, PhoneMessage.TopupResponse> eldest) {
                return size() > 16;
            }
        });
        PhoneMessage.TopupResponse previous = recent.get(request.requestId());
        if (previous != null) {
            return previous;
        }
        long now = System.currentTimeMillis();
        Long last = LAST_TOPUP_AT.get(uuid);
        if (last != null && now - last < 150L) {
            return new PhoneMessage.TopupResponse(request.requestId(), PhoneChannel.RATE_LIMITED, 0, 0);
        }
        TopupPackages.TopupPackage pack = TopupPackages.find(request.packageIndex()).orElse(null);
        if (pack == null) {
            return new PhoneMessage.TopupResponse(request.requestId(), PhoneChannel.INVALID_PACKAGE, 0, 0);
        }
        LAST_TOPUP_AT.put(uuid, now);
        YmtrBalanceBridge.Result result = YmtrBalanceBridge.topup(player, pack);
        int code = switch (result.result()) {
            case OK -> PhoneChannel.OK;
            case INSUFFICIENT_EMERALDS -> PhoneChannel.INSUFFICIENT_EMERALDS;
            case BALANCE_LIMIT -> PhoneChannel.BALANCE_LIMIT;
            case INVALID_PACKAGE -> PhoneChannel.INVALID_PACKAGE;
            case UNAVAILABLE -> PhoneChannel.UNAVAILABLE;
        };
        PhoneMessage.TopupResponse response = new PhoneMessage.TopupResponse(request.requestId(), code,
                result.balance(), result.spent());
        recent.put(request.requestId(), response);
        return response;
    }

    /** Called when the game connection ends; keeps duplicate receipts from growing forever. */
    public static void forget(UUID player) {
        RECENT_TOPUPS.remove(player);
        LAST_TOPUP_AT.remove(player);
    }
}
