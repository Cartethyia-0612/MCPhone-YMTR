package dev.ymtrphone.net;

import dev.ymtrphone.core.LiveModels;

import java.util.List;

/**
 * Connection-scoped balance and live-data cache. All calls happen on the client thread:
 * the loader entrypoints enqueue received envelopes there and the phone tick calls in.
 *
 * <p>Request bookkeeping and the values shown on the phone are deliberately separate.
 * A refresh of a target that already has a value is silent: it neither enters the loading
 * state nor clears the value. Only a changed payload replaces the published value.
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
    private static long balanceRevision;
    private static boolean balanceHasValue;
    private static boolean balanceStale;
    private static long balanceUpdatedAt;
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
    private static long arrivalsRevision;
    private static boolean arrivalsHasValue;
    private static boolean arrivalsStale;
    private static long arrivalsRequestId;
    private static long arrivalsRequestedAt;
    private static long arrivalsUpdatedAt;
    private static boolean arrivalsPending;

    private static String trainsDimension = "";
    private static long trainsRouteId;
    private static int trainsStatus = STATUS_UNKNOWN;
    private static List<LiveModels.TrainInfo> trains = List.of();
    private static long trainsRevision;
    private static boolean trainsHasValue;
    private static boolean trainsStale;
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
        balanceRevision++;
        balanceHasValue = false;
        balanceStale = false;
        balanceUpdatedAt = 0;
        balanceRequestId = 0;
        balanceRequestedAt = 0;
        balancePending = false;
        topupStatus = STATUS_UNKNOWN;
        topupCode = -1;
        topupRequestId = 0;
        topupRequestedAt = 0;
        topupPending = false;
        arrivalsDimension = "";
        arrivalsStationId = 0;
        arrivalsStatus = STATUS_UNKNOWN;
        arrivals = List.of();
        arrivalsRevision++;
        arrivalsHasValue = false;
        arrivalsStale = false;
        arrivalsRequestId = 0;
        arrivalsRequestedAt = 0;
        arrivalsUpdatedAt = 0;
        arrivalsPending = false;
        trainsDimension = "";
        trainsRouteId = 0;
        trainsStatus = STATUS_UNKNOWN;
        trains = List.of();
        trainsRevision++;
        trainsHasValue = false;
        trainsStale = false;
        trainsRequestId = 0;
        trainsRequestedAt = 0;
        trainsUpdatedAt = 0;
        trainsPending = false;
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
        balanceRequestedAt = System.currentTimeMillis();
        if (!balanceHasValue && balanceStatus == STATUS_UNKNOWN) {
            balanceStatus = STATUS_LOADING;
        }
        if (!send(new PhoneMessage.BalanceRequest(id))) {
            balancePending = false;
            if (balanceHasValue) balanceStale = true;
            else balanceStatus = STATUS_UNAVAILABLE;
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
            arrivalsHasValue = false;
            arrivalsStale = false;
            arrivalsStatus = STATUS_LOADING;
            arrivalsRevision++;
        }
        arrivalsDimension = dimension;
        arrivalsStationId = stationId;
        long id = requestId();
        arrivalsRequestId = id;
        arrivalsPending = true;
        arrivalsRequestedAt = System.currentTimeMillis();
        if (!send(new PhoneMessage.ArrivalsRequest(id, dimension, stationId))) {
            arrivalsPending = false;
            if (arrivalsHasValue) arrivalsStale = true;
            else arrivalsStatus = STATUS_UNAVAILABLE;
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
            trainsHasValue = false;
            trainsStale = false;
            trainsStatus = STATUS_LOADING;
            trainsRevision++;
        }
        trainsDimension = dimension;
        trainsRouteId = routeId;
        long id = requestId();
        trainsRequestId = id;
        trainsPending = true;
        trainsRequestedAt = System.currentTimeMillis();
        if (!send(new PhoneMessage.TrainsRequest(id, dimension, routeId))) {
            trainsPending = false;
            if (trainsHasValue) trainsStale = true;
            else trainsStatus = STATUS_UNAVAILABLE;
        }
    }

    public static void expire(long nowMillis) {
        if (balancePending && nowMillis - balanceRequestedAt > 6000) {
            balancePending = false;
            if (balanceHasValue) balanceStale = true;
            else balanceStatus = STATUS_TIMEOUT;
        }
        if (arrivalsPending && nowMillis - arrivalsRequestedAt > 6000) {
            arrivalsPending = false;
            if (arrivalsHasValue) arrivalsStale = true;
            else arrivalsStatus = STATUS_TIMEOUT;
        }
        if (trainsPending && nowMillis - trainsRequestedAt > 6000) {
            trainsPending = false;
            if (trainsHasValue) trainsStale = true;
            else trainsStatus = STATUS_TIMEOUT;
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
                boolean changed = !balanceHasValue || balance != m.balance();
                if (changed) {
                    balance = m.balance();
                    balanceRevision++;
                }
                balanceHasValue = true;
                balanceStale = false;
                balanceStatus = STATUS_OK;
                balanceUpdatedAt = System.currentTimeMillis();
            } else if (balanceHasValue) {
                balanceStale = true;
            } else {
                balanceStatus = STATUS_UNAVAILABLE;
            }
        } else if (message instanceof PhoneMessage.TopupResponse m) {
            if (m.requestId() != topupRequestId) return;
            topupPending = false;
            topupStatus = m.code() == PhoneChannel.OK ? STATUS_OK : STATUS_UNAVAILABLE;
            topupCode = m.code();
            if (m.code() == PhoneChannel.OK) {
                balanceRequestId = 0;
                balancePending = false;
                boolean changed = !balanceHasValue || balance != m.balance();
                if (changed) {
                    balance = m.balance();
                    balanceRevision++;
                }
                balanceHasValue = true;
                balanceStale = false;
                balanceStatus = STATUS_OK;
                balanceUpdatedAt = System.currentTimeMillis();
            }
        } else if (message instanceof PhoneMessage.ArrivalsResponse m) {
            if (m.requestId() != arrivalsRequestId
                    || !m.dimension().equals(arrivalsDimension) || m.stationId() != arrivalsStationId) return;
            arrivalsPending = false;
            if (m.code() == PhoneChannel.OK) {
                if (!arrivalsHasValue || !arrivals.equals(m.arrivals())) {
                    arrivals = m.arrivals();
                    arrivalsRevision++;
                }
                arrivalsHasValue = true;
                arrivalsStale = false;
                arrivalsStatus = STATUS_OK;
                arrivalsUpdatedAt = System.currentTimeMillis();
            } else if (arrivalsHasValue) {
                arrivalsStale = true;
            } else {
                arrivalsStatus = STATUS_UNAVAILABLE;
            }
        } else if (message instanceof PhoneMessage.TrainsResponse m) {
            if (m.requestId() != trainsRequestId
                    || !m.dimension().equals(trainsDimension) || m.routeId() != trainsRouteId) return;
            trainsPending = false;
            if (m.code() == PhoneChannel.OK) {
                if (!trainsHasValue || !trains.equals(m.trains())) {
                    trains = m.trains();
                    trainsRevision++;
                }
                trainsHasValue = true;
                trainsStale = false;
                trainsStatus = STATUS_OK;
                trainsUpdatedAt = System.currentTimeMillis();
            } else if (trainsHasValue) {
                trainsStale = true;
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
    public static long balanceRevision() { return balanceRevision; }
    public static boolean balanceStale() { return balanceStale; }
    public static long balanceUpdatedAt() { return balanceUpdatedAt; }
    public static boolean balancePending() { return balancePending; }
    public static int topupStatus() { return topupStatus; }
    public static int topupCode() { return topupCode; }
    public static boolean topupPending() { return topupPending; }
    public static int arrivalsStatus() { return arrivalsStatus; }
    public static List<LiveModels.Arrival> arrivals() { return arrivals; }
    public static long arrivalsRevision() { return arrivalsRevision; }
    public static boolean arrivalsStale() { return arrivalsStale; }
    public static boolean arrivalsPending() { return arrivalsPending; }
    public static long arrivalsUpdatedAt() { return arrivalsUpdatedAt; }
    public static String arrivalsDimension() { return arrivalsDimension; }
    public static long arrivalsStationId() { return arrivalsStationId; }
    public static int trainsStatus() { return trainsStatus; }
    public static List<LiveModels.TrainInfo> trains() { return trains; }
    public static long trainsRevision() { return trainsRevision; }
    public static boolean trainsStale() { return trainsStale; }
    public static boolean trainsPending() { return trainsPending; }
    public static long trainsUpdatedAt() { return trainsUpdatedAt; }
    public static String trainsDimension() { return trainsDimension; }
    public static long trainsRouteId() { return trainsRouteId; }
}
