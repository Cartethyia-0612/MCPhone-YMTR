package dev.ymtrphone.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Immutable, Minecraft-free view of the current YMTR dimension. */
public final class TransitSnapshot {
    public record Stop(long platformId, long stationId, boolean passThrough) {}

    public record Route(long id, String name, String remark, String number, int color, String mode,
                        boolean circular, List<Stop> stops) {
        public Route {
            stops = List.copyOf(stops);
        }
    }

    public record Station(long id, String name, int zone) {}

    public record Transfer(long firstStationId, long secondStationId) {}

    private final List<Route> routes;
    private final List<Station> stations;
    private final List<Transfer> transfers;
    private final Map<Long, Route> routesById;
    private final Map<Long, Station> stationsById;
    private final Map<Long, Set<Long>> transferGroups;

    public TransitSnapshot(Collection<Route> routes, Collection<Station> stations, Collection<Transfer> transfers) {
        this.routes = List.copyOf(routes);
        this.stations = List.copyOf(stations);
        this.transfers = List.copyOf(transfers);

        Map<Long, Route> routeMap = new LinkedHashMap<>();
        for (Route route : this.routes) {
            routeMap.put(route.id(), route);
        }
        this.routesById = Collections.unmodifiableMap(routeMap);

        Map<Long, Station> stationMap = new LinkedHashMap<>();
        for (Station station : this.stations) {
            stationMap.put(station.id(), station);
        }
        this.stationsById = Collections.unmodifiableMap(stationMap);

        Map<Long, Long> parents = new HashMap<>();
        for (Station station : this.stations) {
            parents.put(station.id(), station.id());
        }
        for (Transfer transfer : this.transfers) {
            if (parents.containsKey(transfer.firstStationId()) && parents.containsKey(transfer.secondStationId())) {
                union(parents, transfer.firstStationId(), transfer.secondStationId());
            }
        }
        Map<Long, Set<Long>> groups = new HashMap<>();
        for (Station station : this.stations) {
            long root = find(parents, station.id());
            groups.computeIfAbsent(root, ignored -> new LinkedHashSet<>()).add(station.id());
        }
        Map<Long, Set<Long>> byStation = new HashMap<>();
        for (Set<Long> group : groups.values()) {
            Set<Long> immutable = Collections.unmodifiableSet(group);
            for (Long id : group) {
                byStation.put(id, immutable);
            }
        }
        this.transferGroups = byStation;
    }

    public static TransitSnapshot empty() {
        return new TransitSnapshot(List.of(), List.of(), List.of());
    }

    public List<Route> routes() { return routes; }
    public List<Station> stations() { return stations; }
    public List<Transfer> transfers() { return transfers; }
    public Route route(long id) { return routesById.get(id); }
    public Station station(long id) { return stationsById.get(id); }

    public Set<Long> transferGroup(long stationId) {
        return transferGroups.getOrDefault(stationId, Set.of(stationId));
    }

    public List<Route> routesAtStation(long stationId) {
        List<Route> result = new ArrayList<>();
        for (Route route : routes) {
            for (Stop stop : route.stops()) {
                if (stop.stationId() == stationId) {
                    result.add(route);
                    break;
                }
            }
        }
        return result;
    }

    private static long find(Map<Long, Long> parents, long id) {
        long parent = parents.get(id);
        if (parent == id) {
            return id;
        }
        long root = find(parents, parent);
        parents.put(id, root);
        return root;
    }

    private static void union(Map<Long, Long> parents, long a, long b) {
        long rootA = find(parents, a);
        long rootB = find(parents, b);
        if (rootA != rootB) {
            parents.put(rootB, rootA);
        }
    }
}
