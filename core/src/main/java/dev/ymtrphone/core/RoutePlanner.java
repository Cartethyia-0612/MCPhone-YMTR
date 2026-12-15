package dev.ymtrphone.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/** Station-level journey planning over ordered route stops. */
public final class RoutePlanner {
    public static final int SECONDS_PER_STOP = 120;
    public static final int SECONDS_PER_TRANSFER = 300;

    public enum Preference { RECOMMENDED, FEWEST_TRANSFERS }

    public record Leg(long routeId, int direction, int boardIndex, int alightIndex,
                      long boardStationId, long alightStationId, int stops) {
        public int seconds() { return stops * SECONDS_PER_STOP; }
    }

    public record Journey(List<Leg> legs, int transfers, int stops, int seconds) {}

    /**
     * ridden is false right after boarding and after changing trains. Only a state reached
     * by actually riding may terminate a journey or transfer again, so an adjoining station
     * area can never quietly stand in for walking to the chosen origin or destination.
     */
    private record State(long routeId, int direction, int index, boolean ridden) {}

    private record Cost(int transfers, int stops) {
        int seconds() {
            return stops * SECONDS_PER_STOP + transfers * SECONDS_PER_TRANSFER;
        }
    }

    private record Edge(State to, boolean transfer) {}

    private record QueueItem(State state, Cost cost) {}

    private RoutePlanner() {}

    public static Optional<Journey> plan(TransitSnapshot snapshot, long fromStationId, long toStationId,
                                         Preference preference) {
        if (snapshot.station(fromStationId) == null || snapshot.station(toStationId) == null) {
            return Optional.empty();
        }
        if (fromStationId == toStationId) {
            return Optional.of(new Journey(List.of(), 0, 0, 0));
        }

        // Transfers may use an adjoining station area. The trip itself starts and ends at
        // the station the player chose, so we never hide an unshown walk before/after a ride.
        List<State> starts = boardingStates(snapshot, Set.of(fromStationId));
        if (starts.isEmpty()) {
            return Optional.empty();
        }

        Map<State, Cost> distances = new HashMap<>();
        Map<State, State> previous = new HashMap<>();
        Comparator<QueueItem> order = preference == Preference.RECOMMENDED
                ? Comparator.comparingInt((QueueItem q) -> q.cost().seconds())
                    .thenComparingInt(q -> q.cost().transfers())
                    .thenComparingInt(q -> q.cost().stops())
                : Comparator.comparingInt((QueueItem q) -> q.cost().transfers())
                    .thenComparingInt(q -> q.cost().stops())
                    .thenComparingInt(q -> q.cost().seconds());
        PriorityQueue<QueueItem> queue = new PriorityQueue<>(order);
        for (State start : starts) {
            Cost zero = new Cost(0, 0);
            if (!distances.containsKey(start)) {
                distances.put(start, zero);
                queue.add(new QueueItem(start, zero));
            }
        }

        State best = null;
        Cost bestCost = null;
        while (!queue.isEmpty()) {
            QueueItem item = queue.poll();
            if (!item.cost().equals(distances.get(item.state()))) {
                continue;
            }
            State state = item.state();
            TransitSnapshot.Route route = snapshot.route(state.routeId());
            if (route == null) {
                continue;
            }
            if (state.ridden() && route.stops().get(state.index()).stationId() == toStationId
                    && !route.stops().get(state.index()).passThrough()) {
                if (best == null || better(item.cost(), bestCost, preference)) {
                    best = state;
                    bestCost = item.cost();
                }
            }

            for (Edge edge : edges(snapshot, route, state)) {
                Cost next = edge.transfer()
                        ? new Cost(item.cost().transfers() + 1, item.cost().stops())
                        : new Cost(item.cost().transfers(), item.cost().stops() + 1);
                Cost old = distances.get(edge.to());
                if (old == null || better(next, old, preference)) {
                    distances.put(edge.to(), next);
                    previous.put(edge.to(), state);
                    queue.add(new QueueItem(edge.to(), next));
                }
            }
        }

        if (best == null) {
            return Optional.empty();
        }
        List<State> path = new ArrayList<>();
        for (State state = best; state != null; state = previous.get(state)) {
            path.add(0, state);
        }
        List<Leg> legs = legs(snapshot, path);
        if (legs.isEmpty()) {
            return Optional.empty();
        }
        int transfers = Math.max(0, legs.size() - 1);
        int stops = legs.stream().mapToInt(Leg::stops).sum();
        return Optional.of(new Journey(legs, transfers, stops, stops * SECONDS_PER_STOP + transfers * SECONDS_PER_TRANSFER));
    }

    private static boolean better(Cost candidate, Cost current, Preference preference) {
        if (current == null) {
            return true;
        }
        if (preference == Preference.RECOMMENDED) {
            if (candidate.seconds() != current.seconds()) {
                return candidate.seconds() < current.seconds();
            }
            if (candidate.transfers() != current.transfers()) {
                return candidate.transfers() < current.transfers();
            }
            return candidate.stops() < current.stops();
        }
        if (candidate.transfers() != current.transfers()) {
            return candidate.transfers() < current.transfers();
        }
        if (candidate.stops() != current.stops()) {
            return candidate.stops() < current.stops();
        }
        return candidate.seconds() < current.seconds();
    }

    private static List<State> boardingStates(TransitSnapshot snapshot, Set<Long> stations) {
        List<State> result = new ArrayList<>();
        for (TransitSnapshot.Route route : snapshot.routes()) {
            for (int i = 0; i < route.stops().size(); i++) {
                TransitSnapshot.Stop stop = route.stops().get(i);
                if (stop.passThrough() || !stations.contains(stop.stationId())) {
                    continue;
                }
                result.add(new State(route.id(), 1, i, false));
                if (!route.circular() && i > 0) {
                    result.add(new State(route.id(), -1, i, false));
                }
            }
        }
        return result;
    }

    private static List<Edge> edges(TransitSnapshot snapshot, TransitSnapshot.Route route, State state) {
        List<Edge> result = new ArrayList<>();
        int size = route.stops().size();
        if (size < 2) {
            return result;
        }
        int delta = state.direction();
        int nextIndex = state.index() + delta;
        if (route.circular()) {
            nextIndex = Math.floorMod(nextIndex, size);
        }
        if (nextIndex >= 0 && nextIndex < size) {
            result.add(new Edge(new State(route.id(), state.direction(), nextIndex, true), false));
        }

        TransitSnapshot.Stop here = route.stops().get(state.index());
        if (here.passThrough() || !state.ridden()) {
            return result;
        }
        Set<State> seen = new HashSet<>();
        for (long stationId : snapshot.transferGroup(here.stationId())) {
            for (TransitSnapshot.Route other : snapshot.routesAtStation(stationId)) {
                // Both directions are already available when boarding the same route at the
                // transfer station. A same-route "transfer" would only create pointless
                // out-and-back rides, so a change of trains always means another route.
                if (other.id() == route.id()) {
                    continue;
                }
                for (int i = 0; i < other.stops().size(); i++) {
                    TransitSnapshot.Stop target = other.stops().get(i);
                    if (target.passThrough() || target.stationId() != stationId) {
                        continue;
                    }
                    for (int direction : directions(other, i)) {
                        State to = new State(other.id(), direction, i, false);
                        if (!to.equals(state) && seen.add(to)) {
                            result.add(new Edge(to, true));
                        }
                    }
                }
            }
        }
        return result;
    }

    private static List<Integer> directions(TransitSnapshot.Route route, int index) {
        if (route.circular()) {
            return List.of(1);
        }
        return index > 0 ? List.of(1, -1) : List.of(1);
    }

    private static List<Leg> legs(TransitSnapshot snapshot, List<State> path) {
        List<Leg> result = new ArrayList<>();
        State boarding = path.get(0);
        State last = boarding;
        boolean rode = false;
        for (int i = 1; i < path.size(); i++) {
            State next = path.get(i);
            boolean sameRide = next.routeId() == last.routeId()
                    && next.direction() == last.direction()
                    && isAdjacent(snapshot.route(last.routeId()), last.index(), next.index(), last.direction());
            if (!sameRide) {
                if (rode) {
                    result.add(leg(snapshot, boarding, last));
                }
                boarding = next;
                rode = false;
            } else {
                rode = true;
            }
            last = next;
        }
        if (rode) {
            result.add(leg(snapshot, boarding, last));
        }
        return result;
    }

    private static boolean isAdjacent(TransitSnapshot.Route route, int from, int to, int direction) {
        if (route == null) {
            return false;
        }
        int expected = from + direction;
        if (route.circular()) {
            expected = Math.floorMod(expected, route.stops().size());
        }
        return to == expected;
    }

    private static Leg leg(TransitSnapshot snapshot, State from, State to) {
        TransitSnapshot.Route route = snapshot.route(from.routeId());
        int stops = 0;
        int index = from.index();
        while (index != to.index()) {
            index = route.circular() ? Math.floorMod(index + from.direction(), route.stops().size())
                    : index + from.direction();
            stops++;
            if (stops > route.stops().size()) {
                break;
            }
        }
        long boardStation = route.stops().get(from.index()).stationId();
        long alightStation = route.stops().get(to.index()).stationId();
        return new Leg(from.routeId(), from.direction(), from.index(), to.index(),
                boardStation, alightStation, stops);
    }
}
