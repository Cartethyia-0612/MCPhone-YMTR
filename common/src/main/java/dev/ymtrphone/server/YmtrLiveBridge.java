package dev.ymtrphone.server;

import dev.ymtrphone.core.ArrivalTiming;
import dev.ymtrphone.core.LiveModels;
import dev.ymtrphone.core.LiveRules;
import dev.ymtrphone.core.RouteLabel;
import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.ScheduleEntry;
import mtr.data.Siding;
import mtr.data.Station;
import mtr.data.TrainServer;
import mtr.path.PathData;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads YMTR's authoritative server simulation. Never used on the client. */
public final class YmtrLiveBridge {
    public static final int MAX_ARRIVALS = 16;
    public static final int MAX_TRAINS = 24;

    private YmtrLiveBridge() {}

    public static List<LiveModels.Arrival> arrivals(ServerPlayer player, String dimension, long stationId) {
        if (!isCurrentDimension(player, dimension)) {
            return null;
        }
        RailwayData data = RailwayData.getInstance(player.level());
        if (data == null || data.dataCache.stationIdMap.get(stationId) == null) {
            return List.of();
        }
        Map<Long, List<ScheduleEntry>> schedules = new HashMap<>();
        data.getSchedulesForStation(schedules, stationId);
        long now = System.currentTimeMillis();
        List<LiveModels.Arrival> result = new ArrayList<>();
        for (Map.Entry<Long, List<ScheduleEntry>> platformEntry : schedules.entrySet()) {
            Platform platform = data.dataCache.platformIdMap.get(platformEntry.getKey());
            if (platformEntry.getValue() == null) {
                continue;
            }
            for (ScheduleEntry entry : platformEntry.getValue()) {
                Route route = data.dataCache.routeIdMap.get(entry.routeId);
                if (route == null || route.isHidden
                        || !LiveRules.arrivalInRange(entry.currentStationIndex, route.platformIds.size())) {
                    continue;
                }
                String destination;
                if (entry.currentStationIndex == route.platformIds.size() - 1) {
                    Station terminal = data.dataCache.platformIdToStation.get(route.getLastPlatformId());
                    destination = terminal == null ? "" : terminal.name;
                } else {
                    destination = route.getDestination(entry.currentStationIndex);
                    if (destination == null || destination.isBlank()) {
                        Station last = data.dataCache.platformIdToStation.get(route.getLastPlatformId());
                        destination = last == null ? "" : last.name;
                    }
                }
                result.add(new LiveModels.Arrival(
                        route.id,
                        routeDisplayName(route, 120),
                        clean(destination, 120),
                        platform == null ? "" : clean(platform.name, 120),
                        route.color,
                        entry.arrivalMillis <= now ? -1 : ArrivalTiming.remainingSeconds(entry.arrivalMillis, now),
                        Math.max(1, entry.trainCars)));
            }
        }
        result.sort(Comparator.comparingInt(LiveModels.Arrival::etaSeconds)
                .thenComparingLong(LiveModels.Arrival::routeId)
                .thenComparing(LiveModels.Arrival::platformName));
        if (result.size() > MAX_ARRIVALS) {
            result = new ArrayList<>(result.subList(0, MAX_ARRIVALS));
        }
        return List.copyOf(result);
    }

    public static List<LiveModels.TrainInfo> trains(ServerPlayer player, String dimension, long routeId) {
        if (!isCurrentDimension(player, dimension)) {
            return null;
        }
        RailwayData data = RailwayData.getInstance(player.level());
        if (data == null) {
            return List.of();
        }
        Route route = data.dataCache.routeIdMap.get(routeId);
        if (route == null || route.isHidden) {
            return List.of();
        }
        DataCache cache = data.dataCache;
        Map<Long, LiveModels.TrainInfo> unique = new HashMap<>();
        Map<Long, List<Boolean>> routeStopFlags = new HashMap<>();
        for (Route.RoutePlatform routeStop : route.platformIds) {
            routeStopFlags.computeIfAbsent(routeStop.platformId, ignored -> new ArrayList<>())
                    .add(routeStop.stopWithoutOpeningDoors);
        }
        for (Siding siding : data.sidings) {
            if (siding == null) {
                continue;
            }
            for (TrainServer train : siding.getTrains()) {
                if (train == null || train.getRouteId() != routeId || !train.getIsOnRoute()
                        || train.isShunting()) {
                    continue;
                }
                List<PathData> path = train.path;
                if (path == null || path.isEmpty()) {
                    continue;
                }
                int currentIndex = train.getIndex(train.getRailProgress(), true);
                List<LiveRules.PathStop> pathStops = new ArrayList<>(path.size());
                for (int i = 0; i < path.size(); i++) {
                    PathData stop = path.get(i);
                    boolean platform = stop != null && cache.platformIdMap.containsKey(stop.savedRailBaseId);
                    boolean passThrough = stop != null && LiveRules.isPassThroughStop(
                            stop.stopWithoutOpeningDoors,
                            stop.savedRailBaseId == 0 ? List.of()
                                    : routeStopFlags.getOrDefault(stop.savedRailBaseId, List.of()));
                    pathStops.add(new LiveRules.PathStop(platform,
                            stop != null && (stop.dwellTime > 0 || i == path.size() - 1),
                            passThrough));
                }
                int nextIndex = LiveRules.nextBoardingStopIndex(pathStops, currentIndex);
                if (nextIndex < 0) {
                    continue;
                }
                PathData nextStop = path.get(nextIndex);
                Platform platform = cache.platformIdMap.get(nextStop.savedRailBaseId);
                Station station = cache.platformIdToStation.get(nextStop.savedRailBaseId);
                if (platform == null || station == null) {
                    continue;
                }
                int state;
                if (train.getDispatchState().isHold()) {
                    state = 3;
                } else if (train.isCurrentlyManual()) {
                    state = 2;
                } else if (train.getSpeed() < 0.001F || train.getDoorValue() > 0.01F) {
                    state = 1;
                } else {
                    state = 0;
                }
                unique.put(train.id, new LiveModels.TrainInfo(clean(station.name, 120),
                        clean(platform.name, 120), Math.max(1, train.trainCars), state));
            }
        }
        List<LiveModels.TrainInfo> result = new ArrayList<>(unique.values());
        result.sort(Comparator.comparing(LiveModels.TrainInfo::nextStation)
                .thenComparing(LiveModels.TrainInfo::state)
                .thenComparing(LiveModels.TrainInfo::nextPlatform));
        if (result.size() > MAX_TRAINS) {
            result = new ArrayList<>(result.subList(0, MAX_TRAINS));
        }
        return List.copyOf(result);
    }

    private static boolean isCurrentDimension(ServerPlayer player, String dimension) {
        return dimension != null && !dimension.isEmpty()
                && player.level().dimension().location().toString().equals(dimension);
    }

    private static String clean(String value, int max) {
        if (value == null) {
            return "";
        }
        String text = value.split("\\|\\|", 2)[0].replace('|', ' ').trim();
        if (text.length() > max) {
            text = text.substring(0, max);
        }
        return text;
    }

    /** Arrival.routeName keeps YMTR's spelling for use when no current snapshot has the route. */
    private static String routeDisplayName(Route route, int max) {
        String number = clean(route.lightRailRouteNumber, max);
        String fallback = number.isBlank() ? "#" + route.id : number;
        String text = RouteLabel.parse(route.name).withFallbackName(fallback).toYmtrName();
        if (text.length() > max) {
            text = text.substring(0, max);
        }
        return text;
    }
}
