package dev.ymtrphone.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoutePlannerTest {
    private static TransitSnapshot.Route route(long id, boolean circular, long... stops) {
        List<TransitSnapshot.Stop> list = new java.util.ArrayList<>();
        for (int i = 0; i < stops.length; i++) {
            list.add(new TransitSnapshot.Stop(1000 + id * 100 + i, stops[i], false));
        }
        return new TransitSnapshot.Route(id, "route" + id, "", "", 0, "train", circular, list);
    }

    private static TransitSnapshot.Station station(long id) {
        return new TransitSnapshot.Station(id, "s" + id, 0);
    }

    private static TransitSnapshot snapshot(List<TransitSnapshot.Route> routes, TransitSnapshot.Transfer... transfers) {
        java.util.List<TransitSnapshot.Station> stations = new java.util.ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (TransitSnapshot.Route route : routes) {
            for (TransitSnapshot.Stop stop : route.stops()) {
                if (seen.add(stop.stationId())) stations.add(station(stop.stationId()));
            }
        }
        return new TransitSnapshot(routes, stations, List.of(transfers));
    }

    @Test
    void recommendsFasterTransferWhileFewestTransfersChoosesDirect() {
        TransitSnapshot snapshot = snapshot(List.of(
                route(1, false, 1, 2, 3),
                route(2, false, 3, 4),
                route(3, false, 1, 10, 11, 12, 13, 14, 4)));
        RoutePlanner.Journey recommended = RoutePlanner.plan(snapshot, 1, 4, RoutePlanner.Preference.RECOMMENDED).orElseThrow();
        assertEquals(1, recommended.transfers());
        assertEquals(3, recommended.stops());
        assertEquals(660, recommended.seconds());
        RoutePlanner.Journey fewest = RoutePlanner.plan(snapshot, 1, 4, RoutePlanner.Preference.FEWEST_TRANSFERS).orElseThrow();
        assertEquals(0, fewest.transfers());
        assertEquals(6, fewest.stops());
        assertEquals(3, fewest.legs().get(0).routeId());
    }

    @Test
    void nonCircularRoutesRunInBothDirections() {
        TransitSnapshot snapshot = snapshot(List.of(route(1, false, 1, 2, 3)));
        RoutePlanner.Journey journey = RoutePlanner.plan(snapshot, 3, 1, RoutePlanner.Preference.RECOMMENDED).orElseThrow();
        assertEquals(1, journey.legs().size());
        assertEquals(-1, journey.legs().get(0).direction());
        assertEquals(2, journey.legs().get(0).stops());
    }

    @Test
    void loopWrapsInStoredOrderOnly() {
        TransitSnapshot snapshot = snapshot(List.of(route(1, true, 1, 2, 3)));
        RoutePlanner.Journey journey = RoutePlanner.plan(snapshot, 2, 1, RoutePlanner.Preference.RECOMMENDED).orElseThrow();
        assertEquals(1, journey.legs().size());
        assertEquals(1, journey.legs().get(0).direction());
        assertEquals(2, journey.legs().get(0).stops());
        assertEquals(0, journey.transfers());
    }

    @Test
    void passThroughStopCannotBeUsedToBoardAlightOrTransfer() {
        List<TransitSnapshot.Stop> stops = List.of(
                new TransitSnapshot.Stop(101, 1, false),
                new TransitSnapshot.Stop(102, 2, true),
                new TransitSnapshot.Stop(103, 3, false));
        TransitSnapshot snapshot = snapshot(List.of(
                new TransitSnapshot.Route(1, "r", "", "", 0, "train", false, stops),
                route(2, false, 2, 4)));
        assertTrue(RoutePlanner.plan(snapshot, 2, 3, RoutePlanner.Preference.RECOMMENDED).isEmpty());
        assertTrue(RoutePlanner.plan(snapshot, 1, 4, RoutePlanner.Preference.RECOMMENDED).isEmpty());
        RoutePlanner.Journey ride = RoutePlanner.plan(snapshot, 1, 3, RoutePlanner.Preference.RECOMMENDED).orElseThrow();
        assertEquals(2, ride.stops());
    }

    @Test
    void connectedStationsWorkAsTransfersButUnconnectedStationsDoNot() {
        TransitSnapshot connected = snapshot(List.of(route(1, false, 1, 2), route(2, false, 3, 4)),
                new TransitSnapshot.Transfer(2, 3));
        assertEquals(1, RoutePlanner.plan(connected, 1, 4, RoutePlanner.Preference.RECOMMENDED).orElseThrow().transfers());
        assertTrue(RoutePlanner.plan(connected, 1, 3, RoutePlanner.Preference.RECOMMENDED).isEmpty(),
                "an adjoining station area is a transfer point, not an unshown walk at the end of a trip");
        TransitSnapshot separate = snapshot(List.of(route(1, false, 1, 2), route(2, false, 3, 4)));
        assertTrue(RoutePlanner.plan(separate, 1, 4, RoutePlanner.Preference.RECOMMENDED).isEmpty());
    }

    @Test
    void sameStationIsTrivialAndDisconnectedStationsHaveNoRoute() {
        TransitSnapshot snapshot = snapshot(List.of(route(1, false, 1, 2), route(2, false, 3, 4)));
        RoutePlanner.Journey same = RoutePlanner.plan(snapshot, 1, 1, RoutePlanner.Preference.RECOMMENDED).orElseThrow();
        assertTrue(same.legs().isEmpty());
        assertEquals(0, same.seconds());
        assertTrue(RoutePlanner.plan(snapshot, 1, 4, RoutePlanner.Preference.RECOMMENDED).isEmpty());
        assertTrue(RoutePlanner.plan(snapshot, 999, 4, RoutePlanner.Preference.RECOMMENDED).isEmpty());
    }
}
