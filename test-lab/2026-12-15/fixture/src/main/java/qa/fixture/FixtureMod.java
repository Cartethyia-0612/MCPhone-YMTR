package qa.fixture;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mtr.data.Depot;
import mtr.data.Platform;
import mtr.data.Rail;
import mtr.data.RailAngle;
import mtr.data.RailType;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.SavedRailBase;
import mtr.data.Siding;
import mtr.data.Station;
import mtr.data.TrainServer;
import mtr.data.TransportMode;
import mtr.path.PathData;
import mtr.path.PathFinder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.minecraft.commands.Commands.literal;

/**
 * Test-only setup harness. It writes ordinary MTR data objects into the disposable QA world,
 * then lets YMTR's own packets, cache, persistence and simulation handle them normally.
 * This JAR is never installed in a normal game and is not part of the addon under test.
 */
public final class FixtureMod implements ModInitializer {
    private static final int FIX_RANGE_START = 9000;
    private static final int FIX_RANGE_END = 9800;

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(literal("ymtrfixture")
                        .requires(source -> source.hasPermission(2))
                        .then(literal("seedstatic").executes(FixtureMod::seedStatic))
                        .then(literal("seedlive").executes(FixtureMod::seedLive))
                        .then(literal("deploy").executes(FixtureMod::deploy))
                        .then(literal("cleartrains").executes(FixtureMod::clearTrains))
                        .then(literal("status").executes(FixtureMod::status))));
    }

    private static int seedStatic(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Level world = player.level();
        RailwayData data = RailwayData.getInstance(world);
        if (data == null) {
            source.sendFailure(Component.literal("No RailwayData for this dimension"));
            return 0;
        }

        removeOwnObjects(data);

        // Stations: name, zone and rectangular area. Only 中央 / 中央东 deliberately overlap.
        // MTR's wire format treats a (0, 0) corner as "no area", so keep every corner non-zero.
        station(data, 9001, "松湾", 1, 1, 1, 30, 30, 0x34A853);
        station(data, 9002, "东门", 1, 100, 0, 130, 30, 0xEA4335);
        station(data, 9003, "公园", 1, 200, 0, 230, 30, 0x34A853);
        station(data, 9004, "中央", 1, 300, 0, 320, 30, 0x34A853);
        station(data, 9005, "白塔", 2, 400, 0, 430, 30, 0x34A853);
        station(data, 9006, "金山", 2, 500, 0, 530, 30, 0x34A853);
        station(data, 9007, "南港", 2, 600, 0, 630, 30, 0xEA4335);
        station(data, 9008, "北港", 1, 100, 100, 130, 130, 0x4285F4);
        station(data, 9009, "湖畔", 2, 200, 100, 230, 130, 0x00ACC1);
        station(data, 9010, "机场", 3, 700, 0, 730, 130, 0xFBBC05);
        station(data, 9011, "公园北", 1, 200, 40, 230, 70, 0xFBBC05);
        station(data, 9012, "中央东", 1, 311, 0, 340, 30, 0xA142F4);
        station(data, 9013, "科技园", 3, 400, 100, 430, 130, 0xA142F4);
        station(data, 9014, "北苑", 3, 500, 100, 530, 130, 0xFBBC05);

        // Platforms. Each gets its own real (isolated) bidirectional platform rail so MTR's
        // load-time validation retains it. Midpoints fall inside the intended station area.
        platform(data, 9201, "1号线站台", 15, 8, TransportMode.TRAIN);
        platform(data, 9221, "环线站台", 15, 22, TransportMode.TRAIN);
        platform(data, 9211, "2号线站台", 115, 22, TransportMode.TRAIN);
        platform(data, 9222, "环线站台", 115, 16, TransportMode.TRAIN);
        platform(data, 9202, "1号线站台", 215, 8, TransportMode.TRAIN);
        platform(data, 9203, "1号线站台", 307, 8, TransportMode.TRAIN);
        platform(data, 9204, "通过站台", 415, 8, TransportMode.TRAIN);
        platform(data, 9205, "1号线站台", 515, 8, TransportMode.TRAIN);
        platform(data, 9206, "1号线站台", 615, 8, TransportMode.TRAIN);
        platform(data, 9212, "2号线站台", 615, 22, TransportMode.TRAIN);
        platform(data, 9223, "环线站台", 115, 110, TransportMode.TRAIN);
        platform(data, 9224, "环线站台", 215, 110, TransportMode.TRAIN);
        platform(data, 9241, "渡轮码头", 215, 122, TransportMode.BOAT);
        platform(data, 9213, "2号线站台", 715, 22, TransportMode.TRAIN);
        platform(data, 9233, "3号线站台", 715, 110, TransportMode.TRAIN);
        platform(data, 9242, "渡轮码头", 715, 122, TransportMode.BOAT);
        platform(data, 9261, "隐藏线站台", 715, 5, TransportMode.TRAIN);
        platform(data, 9251, "支线站台", 215, 55, TransportMode.CABLE_CAR);
        platform(data, 9252, "支线站台", 515, 110, TransportMode.CABLE_CAR);
        platform(data, 9231, "3号线站台", 327, 8, TransportMode.TRAIN);
        platform(data, 9232, "3号线站台", 415, 110, TransportMode.TRAIN);
        platform(data, 9262, "隐藏线站台", 415, 125, TransportMode.TRAIN);

        route(data, 9101, "1号线", "1", 0x34A853, TransportMode.TRAIN, Route.CircularState.NONE, false,
                List.of(new Stop(9201, false), new Stop(9202, false), new Stop(9203, false),
                        new Stop(9204, true), new Stop(9205, false), new Stop(9206, false)));
        route(data, 9102, "2号线", "2", 0xEA4335, TransportMode.TRAIN, Route.CircularState.NONE, false,
                List.of(new Stop(9211, false), new Stop(9212, false), new Stop(9213, false)));
        route(data, 9103, "环线", "L0", 0x4285F4, TransportMode.TRAIN, Route.CircularState.CLOCKWISE, false,
                List.of(new Stop(9221, false), new Stop(9222, false), new Stop(9223, false), new Stop(9224, false)));
        route(data, 9104, "3号线", "3", 0xA142F4, TransportMode.TRAIN, Route.CircularState.NONE, false,
                List.of(new Stop(9231, false), new Stop(9232, false), new Stop(9233, false)));
        route(data, 9105, "汽车支线", "C1", 0xFBBC05, TransportMode.CABLE_CAR, Route.CircularState.NONE, false,
                List.of(new Stop(9251, false), new Stop(9252, false)));
        route(data, 9106, "渡轮线", "F1", 0x00ACC1, TransportMode.BOAT, Route.CircularState.NONE, false,
                List.of(new Stop(9241, false), new Stop(9242, false)));
        route(data, 9107, "员工专线", "H9", 0x9E9E9E, TransportMode.TRAIN, Route.CircularState.NONE, true,
                List.of(new Stop(9261, false), new Stop(9262, false)));

        data.dataCache.sync();
        data.setDirty();
        // YMTR's normal join path sends every data set (including its private signal-block set)
        // to this player in the same protocol the client gets when it joins a saved world.
        data.onPlayerJoin(player);

        source.sendSuccess(() -> Component.literal("QA static fixture seeded: stations=" + data.stations.size()
                + ", platforms=" + data.platforms.size() + ", routes=" + data.routes.size()), true);
        return 1;
    }

    /**
     * Connects the six line-1 platforms into a real rail chain, puts a long siding beyond
     * 南港, assigns a depot around it, and asks MTR's own PathFinder to build the route path.
     * The player must leave and rejoin after this server-side setup so MTR sends the final
     * data set to a fresh client cache.
     */
    private static int seedLive(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        if (seedStatic(context) == 0) {
            return 0;
        }
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        RailwayData data = RailwayData.getInstance(player.level());
        if (data == null) return 0;

        int[] centers = {15, 215, 307, 415, 515, 615};
        for (int i = 0; i < centers.length - 1; i++) {
            connect(data, new BlockPos(centers[i] + 2, 5, 8), new BlockPos(centers[i + 1] - 2, 5, 8),
                    RailType.IRON, TransportMode.TRAIN);
        }

        BlockPos sidingWest = new BlockPos(730, 5, 8);
        BlockPos sidingEast = new BlockPos(790, 5, 8);
        connect(data, new BlockPos(617, 5, 8), sidingWest, RailType.IRON, TransportMode.TRAIN);
        connect(data, sidingWest, sidingEast, RailType.SIDING, TransportMode.TRAIN);

        Siding siding = new Siding(9601, TransportMode.TRAIN, sidingWest, sidingEast, 60.0F);
        siding.name = "QA存车线";
        siding.color = 0x34A853;
        data.sidings.add(siding);

        Depot depot = new Depot(9701, TransportMode.TRAIN);
        depot.name = "QA车辆段";
        depot.color = 0x34A853;
        depot.corner1 = new Tuple<>(725, 0);
        depot.corner2 = new Tuple<>(795, 20);
        depot.routeIds.add(9101L);
        data.depots.add(depot);

        data.dataCache.sync();

        Route route = data.dataCache.routeIdMap.get(9101L);
        List<SavedRailBase> platformsInRoute = new ArrayList<>();
        if (route != null) {
            for (Route.RoutePlatform rp : route.platformIds) {
                Platform platform = data.dataCache.platformIdMap.get(rp.platformId);
                if (platform != null && (platformsInRoute.isEmpty()
                        || platform.id != platformsInRoute.get(platformsInRoute.size() - 1).id)) {
                    platformsInRoute.add(platform);
                }
            }
        }

        List<PathData> mainPath = new ArrayList<>();
        int successful = PathFinder.findPath(mainPath, data.getRailsMap(), platformsInRoute, 1, 256, false);
        String mainLine = "QA live route: platforms=" + platformsInRoute.size()
                + ", pathOk=" + successful + ", pathSegments=" + mainPath.size();
        source.sendSuccess(() -> Component.literal(mainLine), false);

        if (!platformsInRoute.isEmpty() && successful == platformsInRoute.size()) {
            MinecraftServer server = source.getServer();
            int routeResult = siding.generateRoute(server, mainPath, successful, data.getRailsMap(),
                    platformsInRoute.get(0), platformsInRoute.get(platformsInRoute.size() - 1),
                    false, 256, false);
            source.sendSuccess(() -> Component.literal("QA live route: siding generateRoute result="
                    + routeResult + ", cars=" + siding.getTrainCars()
                    + " (expected " + (platformsInRoute.size() + 2) + " successful segments)"), true);
        }
        data.setDirty();
        return 1;
    }

    private static int deploy(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        RailwayData data = RailwayData.getInstance(player.level());
        if (data == null) return 0;
        int count = 0;
        int active = 0;
        for (Siding siding : data.sidings) {
            if (siding.id != 9601) continue;
            for (TrainServer train : new ArrayList<>(siding.getTrains())) {
                train.deployTrain();
                count++;
                if (train.getIsOnRoute()) active++;
            }
        }
        final int queued = count;
        final int alreadyActive = active;
        context.getSource().sendSuccess(() -> Component.literal("QA fixture deploy requested for " + queued
                + " train(s); already on route=" + alreadyActive), true);
        return 1;
    }

    private static int clearTrains(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        RailwayData data = RailwayData.getInstance(player.level());
        if (data == null) return 0;
        int count = 0;
        for (Siding siding : data.sidings) {
            if (siding.id == 9601) {
                count += siding.getTrains().size();
                siding.clearTrains();
            }
        }
        final int removed = count;
        context.getSource().sendSuccess(() -> Component.literal("QA fixture cleared " + removed + " train(s)"), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        RailwayData data = RailwayData.getInstance(player.level());
        if (data == null) return 0;
        context.getSource().sendSuccess(() -> Component.literal(
                "QA fixture status: stations=" + data.stations.size()
                        + ", platforms=" + data.platforms.size()
                        + ", routes=" + data.routes.size()
                        + ", sidings=" + data.sidings.size()
                        + ", depots=" + data.depots.size()), false);
        return 1;
    }

    private static void removeOwnObjects(RailwayData data) {
        data.routes.removeIf(route -> route.id >= FIX_RANGE_START && route.id < FIX_RANGE_END);
        data.platforms.removeIf(platform -> platform.id >= FIX_RANGE_START && platform.id < FIX_RANGE_END);
        data.stations.removeIf(station -> station.id >= FIX_RANGE_START && station.id < FIX_RANGE_END);
        data.sidings.removeIf(siding -> siding.id >= FIX_RANGE_START && siding.id < FIX_RANGE_END);
        data.depots.removeIf(depot -> depot.id >= FIX_RANGE_START && depot.id < FIX_RANGE_END);
        // Only delete rails whose both ends are in the fixture area. The fixture lives far
        // below the world's normal gameplay height so it cannot overlap ordinary rail content.
        data.getRailsMap().entrySet().removeIf(entry ->
                isOwnRailPos(entry.getKey()) && entry.getValue().keySet().stream().allMatch(FixtureMod::isOwnRailPos));
    }

    private static boolean isOwnRailPos(BlockPos pos) {
        return pos.getY() == 5;
    }

    private static void station(RailwayData data, long id, String name, int zone,
                                int x1, int z1, int x2, int z2, int color) {
        Station station = new Station(id);
        station.name = name;
        station.color = color;
        station.zone = zone;
        station.corner1 = new Tuple<>(x1, z1);
        station.corner2 = new Tuple<>(x2, z2);
        data.stations.add(station);
    }

    private static void platform(RailwayData data, long id, String name, int centerX, int z, TransportMode mode) {
        BlockPos west = new BlockPos(centerX - 2, 5, z);
        BlockPos east = new BlockPos(centerX + 2, 5, z);
        Platform platform = new Platform(id, mode, west, east);
        platform.name = name;
        platform.color = 0xFFFFFF;
        data.platforms.add(platform);

        Map<BlockPos, Map<BlockPos, Rail>> rails = data.getRailsMap();
        rails.computeIfAbsent(west, ignored -> new HashMap<>()).put(east,
                new Rail(west, RailAngle.E, east, RailAngle.W, RailType.PLATFORM, mode));
        rails.computeIfAbsent(east, ignored -> new HashMap<>()).put(west,
                new Rail(east, RailAngle.W, west, RailAngle.E, RailType.PLATFORM, mode));
    }

    private static void connect(RailwayData data, BlockPos west, BlockPos east,
                                RailType type, TransportMode mode) {
        Map<BlockPos, Map<BlockPos, Rail>> rails = data.getRailsMap();
        rails.computeIfAbsent(west, ignored -> new HashMap<>()).put(east,
                new Rail(west, RailAngle.E, east, RailAngle.W, type, mode));
        rails.computeIfAbsent(east, ignored -> new HashMap<>()).put(west,
                new Rail(east, RailAngle.W, west, RailAngle.E, type, mode));
    }

    private static void route(RailwayData data, long id, String name, String number, int color,
                              TransportMode mode, Route.CircularState circular, boolean hidden,
                              List<Stop> stops) {
        Route route = new Route(id, mode);
        route.name = name;
        route.lightRailRouteNumber = number;
        route.isLightRailRoute = !number.isBlank();
        route.color = color;
        route.circularState = circular;
        route.isHidden = hidden;
        for (Stop stop : stops) {
            Route.RoutePlatform rp = new Route.RoutePlatform(stop.platformId());
            rp.stopWithoutOpeningDoors = stop.passThrough();
            route.platformIds.add(rp);
        }
        data.routes.add(route);
    }

    private record Stop(long platformId, boolean passThrough) {}
}
