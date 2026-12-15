package dev.ymtrphone.net;

import dev.ymtrphone.core.LiveModels;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientStateTest {
    private static final String OVERWORLD = "minecraft:overworld";

    private final List<PhoneMessage> sent = new ArrayList<>();

    @BeforeEach
    void setUp() {
        ClientState.clear();
        ClientState.setSender(sent::add);
    }

    @AfterEach
    void tearDown() {
        ClientState.setSender(null);
        ClientState.clear();
    }

    private static long lastRequestId(List<PhoneMessage> messages) {
        PhoneMessage message = messages.get(messages.size() - 1);
        if (message instanceof PhoneMessage.BalanceRequest m) return m.requestId();
        if (message instanceof PhoneMessage.ArrivalsRequest m) return m.requestId();
        if (message instanceof PhoneMessage.TrainsRequest m) return m.requestId();
        if (message instanceof PhoneMessage.TopupRequest m) return m.requestId();
        throw new AssertionError("The last message was not a request: " + message);
    }

    private static LiveModels.Arrival arrival(int etaSeconds) {
        return new LiveModels.Arrival(1L, "1号线", "南港", "1 站台", 0x112233, etaSeconds, 2);
    }

    private static LiveModels.TrainInfo train(String station, int state) {
        return new LiveModels.TrainInfo(station, "1 站台", 2, state);
    }

    @Test
    void balanceRefreshIsSilentAndPublishesOnlyChangedValues() {
        long initialRevision = ClientState.balanceRevision();
        ClientState.requestBalance();
        assertEquals(ClientState.STATUS_LOADING, ClientState.balanceStatus());
        assertTrue(ClientState.balancePending());
        assertEquals(1, sent.size());

        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.OK, 100));
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus());
        assertEquals(100, ClientState.balance());
        assertEquals(initialRevision + 1, ClientState.balanceRevision());
        assertFalse(ClientState.balancePending());
        assertFalse(ClientState.balanceStale());

        long shownRevision = ClientState.balanceRevision();
        ClientState.requestBalance();
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus(), "a refresh must not replace the amount with loading");
        assertEquals(100, ClientState.balance());
        assertTrue(ClientState.balancePending());
        assertEquals(shownRevision, ClientState.balanceRevision());

        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.OK, 100));
        assertFalse(ClientState.balancePending());
        assertEquals(shownRevision, ClientState.balanceRevision(), "equal data must not republish");

        ClientState.requestBalance();
        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.OK, 105));
        assertEquals(105, ClientState.balance());
        assertEquals(shownRevision + 1, ClientState.balanceRevision());
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus());
        assertFalse(ClientState.balanceStale());
    }

    @Test
    void balanceFailureKeepsTheLastValueAndMarksItStaleUntilRecovery() {
        ClientState.requestBalance();
        long shownRevision;
        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.OK, 100));
        shownRevision = ClientState.balanceRevision();
        long checkedAt = ClientState.balanceUpdatedAt();

        ClientState.requestBalance();
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus());
        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.UNAVAILABLE, 0));
        assertEquals(100, ClientState.balance());
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus());
        assertTrue(ClientState.balanceStale());
        assertEquals(shownRevision, ClientState.balanceRevision());
        assertEquals(checkedAt, ClientState.balanceUpdatedAt());

        ClientState.requestBalance();
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus(), "retrying keeps stale data instead of flashing loading");
        assertTrue(ClientState.balanceStale());
        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.OK, 100));
        assertFalse(ClientState.balanceStale());
        assertEquals(100, ClientState.balance());
        assertEquals(shownRevision, ClientState.balanceRevision());
        assertTrue(ClientState.balanceUpdatedAt() >= checkedAt);
    }

    @Test
    void arrivalsRefreshPublishesNewCountdownButNotAnIdenticalList() {
        List<LiveModels.Arrival> first = List.of(arrival(60));
        ClientState.requestArrivals(OVERWORLD, 42L);
        assertEquals(ClientState.STATUS_LOADING, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivalsPending());

        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 42L, first));
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
        assertEquals(first, ClientState.arrivals());
        assertFalse(ClientState.arrivalsStale());
        long shownRevision = ClientState.arrivalsRevision();

        ClientState.requestArrivals(OVERWORLD, 42L);
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus(), "a refresh keeps the arrival cards visible");
        assertEquals(1, ClientState.arrivals().size());
        assertEquals(shownRevision, ClientState.arrivalsRevision());
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 42L, first));
        assertEquals(shownRevision, ClientState.arrivalsRevision(), "identical data is not a new publication");
        assertFalse(ClientState.arrivalsPending());

        List<LiveModels.Arrival> later = List.of(arrival(54));
        ClientState.requestArrivals(OVERWORLD, 42L);
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 42L, later));
        assertEquals(later, ClientState.arrivals());
        assertEquals(shownRevision + 1, ClientState.arrivalsRevision());
    }

    @Test
    void arrivalsKeepLastGoodDataOnFailureAndTimeout() {
        List<LiveModels.Arrival> first = List.of(arrival(30));
        ClientState.requestArrivals(OVERWORLD, 42L);
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 42L, first));
        long shownRevision = ClientState.arrivalsRevision();
        long updatedAt = ClientState.arrivalsUpdatedAt();

        ClientState.requestArrivals(OVERWORLD, 42L);
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.UNAVAILABLE, OVERWORLD, 42L, List.of()));
        assertEquals(first, ClientState.arrivals());
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivalsStale());
        assertEquals(shownRevision, ClientState.arrivalsRevision());
        assertEquals(updatedAt, ClientState.arrivalsUpdatedAt());

        ClientState.requestArrivals(OVERWORLD, 42L);
        ClientState.expire(System.currentTimeMillis() + 6001L);
        assertEquals(first, ClientState.arrivals());
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivalsStale());
        assertFalse(ClientState.arrivalsPending());

        ClientState.requestArrivals(OVERWORLD, 42L);
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 42L, first));
        assertFalse(ClientState.arrivalsStale());
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
        assertEquals(shownRevision, ClientState.arrivalsRevision(), "recovery with equal data only clears the stale mark");
    }

    @Test
    void switchingArrivalTargetClearsOldCardsAndIgnoresItsLateReply() {
        ClientState.requestArrivals(OVERWORLD, 42L);
        long oldId = lastRequestId(sent);
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                oldId, PhoneChannel.OK, OVERWORLD, 42L, List.of(arrival(60))));
        long shownRevision = ClientState.arrivalsRevision();

        ClientState.requestArrivals(OVERWORLD, 43L);
        long newId = lastRequestId(sent);
        assertTrue(newId != oldId);
        assertEquals(43L, ClientState.arrivalsStationId());
        assertEquals(ClientState.STATUS_LOADING, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivals().isEmpty());
        assertEquals(0L, ClientState.arrivalsUpdatedAt());
        assertFalse(ClientState.arrivalsStale());
        assertTrue(ClientState.arrivalsRevision() > shownRevision);

        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                oldId, PhoneChannel.OK, OVERWORLD, 42L, List.of(arrival(15))));
        assertEquals(ClientState.STATUS_LOADING, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivals().isEmpty(), "a reply for the previous station must not be published");

        ClientState.handle(new PhoneMessage.ArrivalsResponse(newId, PhoneChannel.OK, OVERWORLD, 43L, List.of()));
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivals().isEmpty(), "an empty successful list is a real published value");
        ClientState.requestArrivals(OVERWORLD, 43L);
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
    }

    @Test
    void trainsFollowTheSameSilentRefreshAndFailureRules() {
        List<LiveModels.TrainInfo> first = List.of(train("金山", 1));
        ClientState.requestTrains(OVERWORLD, 7L);
        assertEquals(ClientState.STATUS_LOADING, ClientState.trainsStatus());
        ClientState.handle(new PhoneMessage.TrainsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 7L, first));
        assertEquals(ClientState.STATUS_OK, ClientState.trainsStatus());
        assertEquals(first, ClientState.trains());
        long shownRevision = ClientState.trainsRevision();

        ClientState.requestTrains(OVERWORLD, 7L);
        assertEquals(ClientState.STATUS_OK, ClientState.trainsStatus());
        assertEquals(first, ClientState.trains(), "the train cards stay on screen during refresh");
        ClientState.handle(new PhoneMessage.TrainsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 7L, first));
        assertEquals(shownRevision, ClientState.trainsRevision());

        ClientState.requestTrains(OVERWORLD, 7L);
        List<LiveModels.TrainInfo> moved = List.of(train("南港", 0));
        ClientState.handle(new PhoneMessage.TrainsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 7L, moved));
        assertEquals(moved, ClientState.trains());
        assertEquals(shownRevision + 1, ClientState.trainsRevision());

        ClientState.requestTrains(OVERWORLD, 7L);
        ClientState.handle(new PhoneMessage.TrainsResponse(
                lastRequestId(sent), PhoneChannel.UNAVAILABLE, OVERWORLD, 7L, List.of()));
        assertEquals(moved, ClientState.trains());
        assertEquals(ClientState.STATUS_OK, ClientState.trainsStatus());
        assertTrue(ClientState.trainsStale());

        ClientState.requestTrains(OVERWORLD, 7L);
        ClientState.handle(new PhoneMessage.TrainsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 7L, moved));
        assertFalse(ClientState.trainsStale());
        assertEquals(ClientState.STATUS_OK, ClientState.trainsStatus());
    }

    @Test
    void aRetryWithoutDataDoesNotFlashLoadingAgain() {
        ClientState.requestArrivals(OVERWORLD, 42L);
        ClientState.expire(System.currentTimeMillis() + 6001L);
        assertEquals(ClientState.STATUS_TIMEOUT, ClientState.arrivalsStatus());
        assertFalse(ClientState.arrivalsPending());

        ClientState.requestArrivals(OVERWORLD, 42L);
        assertEquals(ClientState.STATUS_TIMEOUT, ClientState.arrivalsStatus());
        ClientState.handle(new PhoneMessage.ArrivalsResponse(
                lastRequestId(sent), PhoneChannel.OK, OVERWORLD, 42L, List.of()));
        assertEquals(ClientState.STATUS_OK, ClientState.arrivalsStatus());
        assertTrue(ClientState.arrivals().isEmpty());
    }

    @Test
    void aTopupReceiptWinsOverAnOlderBalancePoll() {
        ClientState.requestBalance();
        long oldBalanceRequest = lastRequestId(sent);
        ClientState.requestTopup(0);
        long topupRequest = lastRequestId(sent);
        long before = ClientState.balanceRevision();

        ClientState.handle(new PhoneMessage.TopupResponse(topupRequest, PhoneChannel.OK, 150, 10));
        assertEquals(150, ClientState.balance());
        assertEquals(ClientState.STATUS_OK, ClientState.balanceStatus());
        assertEquals(before + 1, ClientState.balanceRevision());
        assertFalse(ClientState.topupPending());

        ClientState.handle(new PhoneMessage.BalanceResponse(oldBalanceRequest, PhoneChannel.OK, 100));
        assertEquals(150, ClientState.balance(), "the older poll must not undo the receipt balance");
        assertFalse(ClientState.balancePending());
        assertEquals(before + 1, ClientState.balanceRevision());

        ClientState.requestBalance();
        assertTrue(lastRequestId(sent) != oldBalanceRequest);
        ClientState.handle(new PhoneMessage.BalanceResponse(lastRequestId(sent), PhoneChannel.OK, 150));
        assertEquals(before + 1, ClientState.balanceRevision());
        assertEquals(150, ClientState.balance());
    }
}
