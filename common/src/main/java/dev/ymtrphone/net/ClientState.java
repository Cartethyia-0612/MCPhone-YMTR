package dev.ymtrphone.net;

import dev.ymtrphone.core.LiveModels;

import java.util.List;

/**
 * Connection-scoped balance and live-data cache. All calls happen on the client thread:
 * the loader entrypoints enqueue received envelopes there and the phone tick calls in.
 */
public final class ClientState {
    public interface Sender {
        void send(PhoneMessage message) throws Exception;
    }

    public static final int STATUS_UNKNOWN = 0;
    public static final int STATUS_LOADING = 1;
    public static final int STATUS_OK = 2;
    public static final int STATUS_UNAVAILABLE = 3;
    public static final int STATUS_TIMEOUT = 4;

    public record LiveArrivals(String dimension, long stationId, int status, List<LiveModels.Arrival> arrivals,
                               long updatedAtMillis) {}
    public record LiveTrains(String dimension, long routeId, int status, List<LiveModels.TrainInfo> trains,
                             long updatedAtMillis) {}

    private static Sender sender;
    private static long nextRequestId = System.nanoTime() & 0x3fff_ffffL;

    private static int balanceStatus = STATUS_UNKNOWN;
    private static int balance;
    private static long balanceRequestId;
    private static long balanceRequestedAt;
    private static boolean balancePending;

    private static int topupStatus = STATUS_UNKNOWN;
    private static int topupCode = -1;
    private static long topupRequestId;
    private static long topupRequestedAt;
    private static boolean topupPending;

    private static String arrivalsDimension = "";
    private static long arrivalsStationId;
    private static int arrivalsStatus = STATUS_UNKNOWN;
    private static List<LiveModels.Arrival> arrivals = List.of();
    private static long arrivalsRequestId;
    private static long arrivalsRequestedAt;
    private static long arrivalsUpdatedAt;
    private static boolean arrivalsPending;

    private static String trainsDimension = "";
    private static long trainsRouteId;
    private static int trainsStatus = STATUS_UNKNOWN;
    private static List<LiveModels.TrainInfo> trains = List.of();
    private static long trainsRequestId;
    private static long trainsRequestedAt;
    private static long trainsUpdatedAt;
    private static boolean trainsPending;

    private ClientState() {}

    public static void setSender(Sender value) {
        sender = value;
    }

    public static void clear() {
        balanceStatus = STATUS_UNKNOWN;
        balance = 0;
        balancePending = false;
        topupStatus = STATUS_UNKNOWN;
        topupCode = -1;
        topupPending = false;
        arrivalsDimension = "";
        arrivalsStationId = 0;
        arrivalsStatus = STATUS_UNKNOWN;
        arrivals = List.of();
        arrivalsPending = false;
        arrivalsUpdatedAt = 0;
        trainsDimension = "";
        trainsRouteId = 0;
        trainsStatus = STATUS_UNKNOWN;
        trains = List.of();
        trainsPending = false;
        trainsUpdatedAt = 0;
    }

    public static void dismissTopupNotice() {
        if (!topupPending) {
            topupStatus = STATUS_UNKNOWN;
            topupCode = -1;
        }
    }

    private static long requestId() {
        return ++nextRequestId;
    }

    private static boolean send(PhoneMessage message) {
        if (sender == null) {
            return false;
        }
        try {
            sender.send(message);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void requestBalance() {
        if (balancePending) {
            return;
        }
        long id = requestId();
        balanceRequestId = id;
        balancePending = true;
        balanceStatus = STATUS_LOADING;
        balanceRequestedAt = System.currentTimeMillis();
        if (!send(new PhoneMessage.BalanceRequest(id))) {
            balancePending = false;
            balanceStatus = STATUS_UNAVAILABLE;
        }
    }

    public static void requestTopup(int packageIndex) {
        if (topupPending) {
            return;
        }
        long id = requestId();
        topupRequestId = id;
        topupPending = true;
        topupStatus = STATUS_LOADING;
        topupCode = -1;
        topupRequestedAt = System.currentTimeMillis();
        if (!send(new PhoneMessage.TopupRequest(id, packageIndex))) {
            topupPending = false;
            topupStatus = STATUS_UNAVAILABLE;
        }
    }

    public static void requestArrivals(String dimension, long stationId) {
        boolean same = dimension.equals(arrivalsDimension) && stationId == arrivalsStationId;
        if (arrivalsPending && same) {
            return;
        }
        if (!same) {
            arrivals = List.of();
            arrivalsUpdatedAt = 0;
        }
        arrivalsDimension = dimension;
        arrivalsStationId = stationId;
        long id = requestId();
        arrivalsRequestId = id;
        arrivalsPending = true;
        arrivalsStatus = STATUS_LOADING;
        arrivalsRequestedAt = System.currentTimeMillis();
        if (!send(new PhoneMessage.ArrivalsRequest(id, dimension, stationId))) {
            arrivalsPending = false;
            arrivalsStatus = STATUS_UNAVAILABLE;
        }
    }

    public static void requestTrains(String dimension, long routeId) {
        boolean same = dimension.equals(trainsDimension) && routeId == trainsRouteId;
        if (trainsPending && same) {
            return;
        }
        if (!same) {
            trains = List.of();
            trainsUpdatedAt = 0;
        }
        trainsDimension = dimension;
        trainsRouteId = routeId;
        long id = requestId();
        trainsRequestId = id;
        trainsPending = true;
        trainsStatus = STATUS_LOADING;
        trainsRequestedAt = System.currentTimeMillis();
        if (!send(new PhoneMessage.TrainsRequest(id, dimension, routeId))) {
            trainsPending = false;
            trainsStatus = STATUS_UNAVAILABLE;
        }
    }

    public static void expire(long nowMillis) {
        if (balancePending && nowMillis - balanceRequestedAt > 6000) {
            balancePending = false;
            balanceStatus = STATUS_TIMEOUT;
        }
        if (arrivalsPending && nowMillis - arrivalsRequestedAt > 6000) {
            arrivalsPending = false;
            arrivalsStatus = STATUS_TIMEOUT;
        }
        if (trainsPending && nowMillis - trainsRequestedAt > 6000) {
            trainsPending = false;
            trainsStatus = STATUS_TIMEOUT;
        }
        if (topupPending && nowMillis - topupRequestedAt > 6000) {
            topupPending = false;
            topupStatus = STATUS_TIMEOUT;
            requestBalance();
        }
    }

    public static void handle(PhoneMessage message) {
        if (message instanceof PhoneMessage.BalanceResponse m) {
            if (m.requestId() != balanceRequestId) return;
            balancePending = false;
            if (m.code() == PhoneChannel.OK) {
                balance = m.balance();
                balanceStatus = STATUS_OK;
            } else {
                balanceStatus = STATUS_UNAVAILABLE;
            }
        } else if (message instanceof PhoneMessage.TopupResponse m) {
            if (m.requestId() != topupRequestId) return;
            topupPending = false;
            topupStatus = m.code() == PhoneChannel.OK ? STATUS_OK : STATUS_UNAVAILABLE;
            topupCode = m.code();
            if (m.code() == PhoneChannel.OK) {
                balance = m.balance();
                balanceStatus = STATUS_OK;
            }
        } else if (message instanceof PhoneMessage.ArrivalsResponse m) {
            if (m.requestId() != arrivalsRequestId) return;
            arrivalsPending = false;
            if (m.code() == PhoneChannel.OK) {
                arrivals = m.arrivals();
                arrivalsStatus = STATUS_OK;
                arrivalsUpdatedAt = System.currentTimeMillis();
            } else {
                arrivalsStatus = STATUS_UNAVAILABLE;
            }
        } else if (message instanceof PhoneMessage.TrainsResponse m) {
            if (m.requestId() != trainsRequestId) return;
            trainsPending = false;
            if (m.code() == PhoneChannel.OK) {
                trains = m.trains();
                trainsStatus = STATUS_OK;
                trainsUpdatedAt = System.currentTimeMillis();
            } else {
                trainsStatus = STATUS_UNAVAILABLE;
            }
        }
    }

    public static void acceptArrivals(PhoneMessage.ArrivalsResponse m) {
        if (m.requestId() == arrivalsRequestId) {
            handle(m);
        }
    }

    public static int balanceStatus() { return balanceStatus; }
    public static int balance() { return balance; }
    public static boolean balancePending() { return balancePending; }
    public static int topupStatus() { return topupStatus; }
    public static int topupCode() { return topupCode; }
    public static boolean topupPending() { return topupPending; }
    public static int arrivalsStatus() { return arrivalsStatus; }
    public static List<LiveModels.Arrival> arrivals() { return arrivals; }
    public static long arrivalsUpdatedAt() { return arrivalsUpdatedAt; }
    public static String arrivalsDimension() { return arrivalsDimension; }
    public static long arrivalsStationId() { return arrivalsStationId; }
    public static int trainsStatus() { return trainsStatus; }
    public static List<LiveModels.TrainInfo> trains() { return trains; }
    public static long trainsUpdatedAt() { return trainsUpdatedAt; }
    public static String trainsDimension() { return trainsDimension; }
    public static long trainsRouteId() { return trainsRouteId; }
}
