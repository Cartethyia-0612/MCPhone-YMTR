package dev.ymtrphone.client;

import dev.ymtrphone.core.RouteLabel;
import dev.ymtrphone.core.TransitSnapshot;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.Station;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Converts YMTR's already-synchronised client view into the add-on's immutable model. */
public final class YmtrClientAdapter {
    private YmtrClientAdapter() {}

    public static TransitSnapshot snapshot() {
        Collection<Station> clientStations = ClientData.STATIONS;
        Collection<Route> clientRoutes = ClientData.ROUTES;
        if (clientStations == null || clientRoutes == null) {
            return TransitSnapshot.empty();
        }
        var cache = ClientData.DATA_CACHE;
        Map<Long, Station> stations = new HashMap<>();
        for (Station station : new ArrayList<>(clientStations)) {
            if (station != null) stations.put(station.id, station);
        }
        Map<Long, Platform> platforms = new HashMap<>(cache.platformIdMap);
        Map<Long, Station> platformStations = new HashMap<>(cache.platformIdToStation);
        List<TransitSnapshot.Station> outStations = new ArrayList<>();
        for (Station station : stations.values()) {
            outStations.add(new TransitSnapshot.Station(station.id, clean(station.name), station.zone));
        }
        outStations.sort(Comparator.comparing(TransitSnapshot.Station::name).thenComparingLong(TransitSnapshot.Station::id));

        List<TransitSnapshot.Route> outRoutes = new ArrayList<>();
        for (Route route : new ArrayList<>(clientRoutes)) {
            if (route == null || route.isHidden) continue;
            List<TransitSnapshot.Stop> stops = new ArrayList<>();
            for (Route.RoutePlatform item : new ArrayList<>(route.platformIds)) {
                Platform platform = platforms.get(item.platformId);
                Station station = platformStations.get(item.platformId);
                if (platform == null || station == null || !stations.containsKey(station.id)) continue;
                stops.add(new TransitSnapshot.Stop(item.platformId, station.id, item.stopWithoutOpeningDoors));
            }
            if (stops.isEmpty()) continue;
            String number = clean(route.lightRailRouteNumber);
            RouteLabel label = RouteLabel.parse(route.name)
                    .withFallbackName(number.isBlank() ? "#" + route.id : number);
            String mode = route.transportMode == null ? "train" : route.transportMode.name().toLowerCase(Locale.ROOT);
            outRoutes.add(new TransitSnapshot.Route(route.id, label.name(), label.remark(), number, route.color, mode,
                    route.circularState != Route.CircularState.NONE, stops));
        }
        outRoutes.sort(Comparator.comparing(TransitSnapshot.Route::name)
                .thenComparing(TransitSnapshot.Route::remark)
                .thenComparing(TransitSnapshot.Route::number)
                .thenComparingLong(TransitSnapshot.Route::id));

        Set<String> seen = new HashSet<>();
        List<TransitSnapshot.Transfer> transfers = new ArrayList<>();
        for (Station station : new ArrayList<>(cache.stationIdToConnectingStations.keySet())) {
            Set<Station> linked = cache.stationIdToConnectingStations.get(station);
            if (linked == null) continue;
            for (Station other : new ArrayList<>(linked)) {
                if (other == null || !stations.containsKey(other.id)) continue;
                long low = Math.min(station.id, other.id);
                long high = Math.max(station.id, other.id);
                if (low != high && seen.add(low + ":" + high)) {
                    transfers.add(new TransitSnapshot.Transfer(low, high));
                }
            }
        }
        return new TransitSnapshot(outRoutes, outStations, transfers);
    }

    /** Cheap enough to compare at page refresh; triggers a rebuild after YMTR data changes. */
    public static long fingerprint(TransitSnapshot snapshot) {
        long hash = 1125899906842597L;
        for (TransitSnapshot.Route route : snapshot.routes()) {
            hash = 31 * hash + route.id();
            hash = 31 * hash + route.name().hashCode();
            hash = 31 * hash + route.remark().hashCode();
            hash = 31 * hash + route.number().hashCode();
            hash = 31 * hash + route.mode().hashCode();
            hash = 31 * hash + route.color();
            hash = 31 * hash + (route.circular() ? 1 : 0);
            for (TransitSnapshot.Stop stop : route.stops()) {
                hash = 31 * hash + stop.platformId();
                hash = 31 * hash + stop.stationId();
                hash = 31 * hash + (stop.passThrough() ? 1 : 0);
            }
        }
        for (TransitSnapshot.Station station : snapshot.stations()) {
            hash = 31 * hash + station.id();
            hash = 31 * hash + station.name().hashCode();
            hash = 31 * hash + station.zone();
        }
        for (TransitSnapshot.Transfer transfer : snapshot.transfers()) {
            hash = 31 * hash + transfer.firstStationId();
            hash = 31 * hash + transfer.secondStationId();
        }
        return hash;
    }

    private static String clean(String value) {
        if (value == null) return "";
        return value.split("\\|\\|", 2)[0].replace('|', ' ').trim();
    }
}
