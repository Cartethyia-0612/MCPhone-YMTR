package dev.ymtrphone.client;

import com.november.mcphone.api.client.ui.IPhonePage;
import com.november.mcphone.api.client.ui.PhoneCanvas;
import com.november.mcphone.api.client.ui.PhoneStyle;
import dev.ymtrphone.core.ArrivalTiming;
import dev.ymtrphone.core.LiveModels;
import dev.ymtrphone.core.RouteLabel;
import dev.ymtrphone.core.RoutePlanner;
import dev.ymtrphone.core.TextWrap;
import dev.ymtrphone.core.TopupPackages;
import dev.ymtrphone.core.TransitSnapshot;
import dev.ymtrphone.net.ClientState;
import dev.ymtrphone.net.PhoneChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class TransitPage implements IPhonePage {
    private enum Screen {
        HOME, TOPUP, LINES, LINE, STATIONS, STATION, PLANNER, PICK_ORIGIN, PICK_DESTINATION, RESULTS
    }

    private record ViewSignature(Screen screen, int scroll, int maxScroll, String input, boolean inputFocused,
                                 long selectedRouteId, long selectedStationId, Long originId, Long destinationId,
                                 RoutePlanner.Preference preference, RoutePlanner.Journey journey,
                                 boolean planning, boolean planFailed, int planGeneration, String dimension,
                                 long snapshotFingerprint, int balanceStatus, int balance, long balanceRevision,
                                 boolean balanceStale, int topupStatus, int topupCode, boolean topupPending,
                                 int arrivalsStatus, long arrivalsRevision, boolean arrivalsStale,
                                 String arrivalsDimension, long arrivalsStationId, int trainsStatus,
                                 long trainsRevision, boolean trainsStale, String trainsDimension,
                                 long trainsRouteId) {}

    private static final ExecutorService PLANNER_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ymtrphone-planner");
        thread.setDaemon(true);
        return thread;
    });
    private static final int HEADER = 14;

    private final HotspotSet hotspots = new HotspotSet();
    private Screen screen = Screen.HOME;
    private TransitSnapshot snapshot = TransitSnapshot.empty();
    private long snapshotFingerprint;
    private String dimension = "";
    private String input = "";
    private boolean inputFocused;
    private int scroll;
    private int maxScroll;
    private long ticks;
    private HitRect hitClip;
    private long selectedRouteId;
    private long selectedStationId;
    private Long originId;
    private Long destinationId;
    private RoutePlanner.Preference preference = RoutePlanner.Preference.RECOMMENDED;
    private RoutePlanner.Journey journey;
    private boolean planning;
    private boolean planFailed;
    private int planGeneration;

    @Override
    public void onOpen() {
        refreshSnapshot(true);
        ClientState.requestBalance();
    }

    @Override
    public void tick() {
        ticks++;
        long now = System.currentTimeMillis();
        ClientState.expire(now);
        if (ticks % 10 == 0) {
            refreshSnapshot(false);
        }
        if (ticks % 40 == 0 && (screen == Screen.HOME || screen == Screen.TOPUP)) {
            ClientState.requestBalance();
        }
        if (ticks % 60 == 0) {
            if (screen == Screen.STATION) requestArrivals();
            if (screen == Screen.LINE) requestTrains();
        }
    }

    @Override
    public void onClose() {
        inputFocused = false;
        planGeneration++;
        planning = false;
    }

    private static String tr(String key, Object... args) {
        return Tr.t(key, args);
    }

    private void refreshSnapshot(boolean force) {
        Minecraft mc = Minecraft.getInstance();
        String newDimension = mc.level == null ? "" : mc.level.dimension().location().toString();
        TransitSnapshot next;
        try {
            next = newDimension.isEmpty() ? TransitSnapshot.empty() : YmtrClientAdapter.snapshot();
        } catch (Throwable error) {
            next = TransitSnapshot.empty();
        }
        long fp = YmtrClientAdapter.fingerprint(next);
        boolean changed = force || fp != snapshotFingerprint || !newDimension.equals(dimension);
        dimension = newDimension;
        if (!changed) {
            return;
        }
        snapshot = next;
        snapshotFingerprint = fp;
        planGeneration++;
        planning = false;
        journey = null;
        planFailed = false;
        if (screen == Screen.LINE && snapshot.route(selectedRouteId) == null) {
            go(Screen.LINES);
        } else if (screen == Screen.STATION && snapshot.station(selectedStationId) == null) {
            go(Screen.STATIONS);
        }
        if (screen == Screen.RESULTS) {
            screen = Screen.PLANNER;
            scroll = 0;
            journey = null;
            planFailed = false;
            planning = false;
        }
    }

    private void go(Screen next) {
        screen = next;
        scroll = 0;
        maxScroll = 0;
        inputFocused = false;
        input = "";
        hotspots.clear();
    }

    private void openTopup() {
        ClientState.dismissTopupNotice();
        go(Screen.TOPUP);
    }

    private void openLine(long id) {
        selectedRouteId = id;
        go(Screen.LINE);
        requestTrains();
    }

    private void openStation(long id) {
        selectedStationId = id;
        go(Screen.STATION);
        requestArrivals();
    }

    private void requestArrivals() {
        if (!dimension.isEmpty() && selectedStationId != 0) {
            ClientState.requestArrivals(dimension, selectedStationId);
        }
    }

    private void requestTrains() {
        if (!dimension.isEmpty() && selectedRouteId != 0) {
            ClientState.requestTrains(dimension, selectedRouteId);
        }
    }

    @Override
    public void render(PhoneCanvas c) {
        hotspots.clear();
        c.graphics().fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), c.style().screenBackground());
        switch (screen) {
            case HOME -> renderHome(c);
            case TOPUP -> renderTopup(c);
            case LINES -> renderLines(c);
            case LINE -> renderLine(c);
            case STATIONS -> renderStations(c);
            case STATION -> renderStation(c);
            case PLANNER -> renderPlanner(c);
            case PICK_ORIGIN -> renderPicker(c, true);
            case PICK_DESTINATION -> renderPicker(c, false);
            case RESULTS -> renderResults(c);
        }
        hotspots.rendered(viewSignature());
    }

    private ViewSignature viewSignature() {
        return new ViewSignature(screen, scroll, maxScroll, input, inputFocused, selectedRouteId,
                selectedStationId, originId, destinationId, preference, journey, planning, planFailed,
                planGeneration, dimension, snapshotFingerprint, ClientState.balanceStatus(), ClientState.balance(),
                ClientState.balanceRevision(), ClientState.balanceStale(), ClientState.topupStatus(),
                ClientState.topupCode(), ClientState.topupPending(), ClientState.arrivalsStatus(),
                ClientState.arrivalsRevision(), ClientState.arrivalsStale(), ClientState.arrivalsDimension(),
                ClientState.arrivalsStationId(), ClientState.trainsStatus(), ClientState.trainsRevision(),
                ClientState.trainsStale(), ClientState.trainsDimension(), ClientState.trainsRouteId());
    }

    private void invalidateHotspots() {
        hotspots.clear();
    }

    private void renderHome(PhoneCanvas c) {
        int x = c.x() + 4;
        int y = c.y() + 4;
        int w = c.width() - 8;
        PhoneStyle st = c.style();
        text(c, tr("ymtrphone.app.name"), x, y, st.titleColor());
        y += 13;
        fill(c, x, y, w, 37, st.buttonColor());
        text(c, tr("ymtrphone.home.balance"), x + 5, y + 4, st.subtleColor());
        String balance;
        int status = ClientState.balanceStatus();
        if (status == ClientState.STATUS_OK) {
            balance = "$" + ClientState.balance();
        } else if (status == ClientState.STATUS_LOADING) {
            balance = "…";
        } else if (status == ClientState.STATUS_UNKNOWN) {
            balance = tr("ymtrphone.home.balance_unknown");
        } else {
            balance = tr("ymtrphone.common.unavailable");
        }
        text(c, trim(c.font(), balance, w - 10), x + 5, y + 18, st.accentColor());
        if (status == ClientState.STATUS_OK && ClientState.balanceStale()) {
            text(c, trim(c.font(), tr("ymtrphone.common.stale"), w - 10), x + 5, y + 27, st.subtleColor());
        }
        y += 44;

        int gap = 4;
        int bw = (w - gap) / 2;
        int bh = 24;
        button(c, tr("ymtrphone.home.topup"), x, y, bw, bh, true, this::openTopup);
        button(c, tr("ymtrphone.home.lines"), x + bw + gap, y, w - bw - gap, bh, true, () -> go(Screen.LINES));
        y += bh + gap;
        button(c, tr("ymtrphone.home.stations"), x, y, bw, bh, true, () -> go(Screen.STATIONS));
        button(c, tr("ymtrphone.home.planner"), x + bw + gap, y, w - bw - gap, bh, true, () -> go(Screen.PLANNER));
        y += bh + 8;
        paragraph(c, tr("ymtrphone.home.hint"), x, y, w, st.subtleColor());
    }

    private void renderTopup(PhoneCanvas c) {
        int x = c.x() + 4;
        int w = c.width() - 8;
        header(c, tr("ymtrphone.topup.title"), () -> go(Screen.HOME));
        PhoneStyle st = c.style();
        int y = c.y() + HEADER + 3;
        String bal = ClientState.balanceStatus() == ClientState.STATUS_OK
                ? "$" + ClientState.balance() : (ClientState.balanceStatus() == ClientState.STATUS_LOADING ? "…" : tr("ymtrphone.common.unavailable"));
        text(c, tr("ymtrphone.topup.balance", bal), x, y, st.bodyColor());
        y += 10;
        if (ClientState.balanceStatus() == ClientState.STATUS_OK && ClientState.balanceStale()) {
            text(c, trim(c.font(), tr("ymtrphone.common.stale"), w), x, y, st.subtleColor());
            y += 10;
        }
        int emeralds = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) emeralds = mc.player.getInventory().countItem(Items.EMERALD);
        text(c, tr("ymtrphone.topup.emeralds", emeralds), x, y, st.subtleColor());
        y += 11;
        if (ClientState.topupPending()) {
            text(c, tr("ymtrphone.topup.processing"), x, y, st.accentColor());
            y += 11;
        } else if (ClientState.topupCode() >= 0) {
            String msg = topupMessage(ClientState.topupCode());
            for (String line : TextWrap.wrap(msg, w, c.font()::width)) {
                c.graphics().drawString(c.font(), line, x, y, ClientState.topupCode() == PhoneChannel.OK ? st.accentColor() : st.titleColor(), false);
                y += 10;
            }
            y += 2;
        }
        final int top = y;
        List<TopupPackages.TopupPackage> packs = TopupPackages.all();
        int rowH = 23;
        int contentH = packs.size() * rowH;
        scrollList(c, top, contentH, () -> {
            final int start = top - scroll;
            for (int i = 0; i < packs.size(); i++) {
                TopupPackages.TopupPackage pack = packs.get(i);
                int ry = start + i * rowH;
                if (ry + rowH < top || ry > c.y() + c.height()) continue;
                boolean hover = c.hovered(x, ry + 1, w, rowH - 2);
                fill(c, x, ry + 1, w, rowH - 2, hover ? st.buttonHoverColor() : st.buttonColor());
                text(c, "$" + pack.credit(), x + 4, ry + 3, st.titleColor());
                text(c, tr("ymtrphone.topup.cost", pack.emeralds()), x + 4, ry + 13, st.subtleColor());
                final int index = pack.index();
                addHotspot(x, ry + 1, w, rowH - 2, () -> {
                    inputFocused = false;
                    if (!ClientState.topupPending()) ClientState.requestTopup(index);
                });
            }
        });
    }

    private String topupMessage(int code) {
        return switch (code) {
            case PhoneChannel.OK -> tr("ymtrphone.topup.success");
            case PhoneChannel.INSUFFICIENT_EMERALDS -> tr("ymtrphone.topup.insufficient");
            case PhoneChannel.BALANCE_LIMIT -> tr("ymtrphone.topup.limit");
            case PhoneChannel.INVALID_PACKAGE -> tr("ymtrphone.topup.invalid");
            case PhoneChannel.RATE_LIMITED -> tr("ymtrphone.topup.rate");
            case PhoneChannel.UNAVAILABLE -> tr("ymtrphone.common.unavailable");
            default -> ClientState.topupStatus() == ClientState.STATUS_TIMEOUT
                    ? tr("ymtrphone.topup.unknown") : tr("ymtrphone.common.unavailable");
        };
    }

    private List<TransitSnapshot.Route> filteredRoutes() {
        String q = input.trim().toLowerCase(Locale.ROOT);
        List<TransitSnapshot.Route> list = new ArrayList<>();
        for (TransitSnapshot.Route route : snapshot.routes()) {
            if (q.isEmpty() || route.name().toLowerCase(Locale.ROOT).contains(q)
                    || route.remark().toLowerCase(Locale.ROOT).contains(q)
                    || route.number().toLowerCase(Locale.ROOT).contains(q)) {
                list.add(route);
            }
        }
        return list;
    }

    private List<TransitSnapshot.Station> filteredStations() {
        String q = input.trim().toLowerCase(Locale.ROOT);
        List<TransitSnapshot.Station> list = new ArrayList<>();
        for (TransitSnapshot.Station station : snapshot.stations()) {
            if (q.isEmpty() || station.name().toLowerCase(Locale.ROOT).contains(q)) list.add(station);
        }
        return list;
    }

    private void renderLines(PhoneCanvas c) {
        header(c, tr("ymtrphone.lines.title"), () -> go(Screen.HOME));
        search(c, c.y() + HEADER + 2, tr("ymtrphone.lines.search"));
        List<TransitSnapshot.Route> routes = filteredRoutes();
        int top = c.y() + HEADER + 16;
        scrollList(c, top, routes.size() * 28, () -> {
            if (snapshot.routes().isEmpty()) {
                paragraph(c, tr("ymtrphone.lines.empty"), c.x() + 4, top - scroll + 2, c.width() - 8, c.style().subtleColor());
            } else if (routes.isEmpty()) {
                text(c, tr("ymtrphone.lines.search_empty"), c.x() + 4, top - scroll + 2, c.style().subtleColor());
            }
            for (int i = 0; i < routes.size(); i++) {
                TransitSnapshot.Route route = routes.get(i);
                int ry = top - scroll + i * 28;
                routeRow(c, route, ry, 27, () -> openLine(route.id()));
            }
        });
    }

    private void routeRow(PhoneCanvas c, TransitSnapshot.Route route, int y, int h, Runnable action) {
        int x = c.x() + 4;
        int w = c.width() - 8;
        if (y + h < c.y() + HEADER || y > c.y() + c.height()) return;
        PhoneStyle st = c.style();
        boolean hover = c.hovered(x, y, w, h - 1);
        fill(c, x, y, w, h - 1, hover ? st.buttonHoverColor() : st.buttonColor());
        fill(c, x, y, 3, h - 1, color(route.color()));
        text(c, trim(c.font(), route.name(), w - 12), x + 7, y + 4, st.titleColor());
        String meta = withRemark(route, modeName(route.mode())
                + (route.number().isBlank() ? "" : " · " + route.number())
                + (route.circular() ? " · " + tr("ymtrphone.lines.circular") : ""));
        text(c, trim(c.font(), meta, w - 12), x + 7, y + 15, st.subtleColor());
        addHotspot(x, y, w, h - 1, action);
    }

    private void renderLine(PhoneCanvas c) {
        TransitSnapshot.Route route = snapshot.route(selectedRouteId);
        if (route == null) {
            go(Screen.LINES);
            return;
        }
        header(c, trim(c.font(), route.name(), c.width() - 26), () -> go(Screen.LINES));
        int top = c.y() + HEADER;
        int x = c.x() + 4;
        int w = c.width() - 8;
        PhoneStyle st = c.style();
        int trainsStatus = ClientState.trainsStatus();
        boolean matching = (dimension.equals(ClientState.trainsDimension()) && selectedRouteId == ClientState.trainsRouteId());
        List<LiveModels.TrainInfo> trains = matching ? ClientState.trains() : List.of();
        boolean stale = matching && ClientState.trainsStale();
        int shownTrains = Math.min(trains.size(), 8);
        int trainsHeight = 26 + (trains.isEmpty() ? 16
                : shownTrains * 31 + (trains.size() > shownTrains ? 10 : 0))
                + (stale ? 11 : 0);
        int contentH = 22 + trainsHeight + 20 + route.stops().size() * 16 + 8;
        scrollList(c, top, contentH, () -> {
            int y = top - scroll + 3;
            fill(c, x, y, w, 16, st.buttonColor());
            fill(c, x, y, 3, 16, color(route.color()));
            text(c, trim(c.font(), withRemark(route, modeName(route.mode())
                    + (route.number().isBlank() ? "" : " · " + route.number())), w - 8), x + 7, y + 4, st.bodyColor());
            y += 21;
            text(c, tr("ymtrphone.line.trains"), x, y, st.titleColor());
            y += 11;
            if (stale) {
                text(c, tr("ymtrphone.common.stale"), x, y, st.subtleColor());
                y += 11;
            }
            if (!matching || (trainsStatus == ClientState.STATUS_LOADING && trains.isEmpty())) {
                text(c, tr("ymtrphone.common.loading"), x, y, st.subtleColor());
                y = top - scroll + 22 + 26;
            } else if (trainsStatus != ClientState.STATUS_OK && trains.isEmpty()) {
                text(c, tr("ymtrphone.line.trains_unavailable"), x, y, st.subtleColor());
                y = top - scroll + 22 + 26;
            } else if (trains.isEmpty()) {
                text(c, tr("ymtrphone.line.trains_empty"), x, y, st.subtleColor());
                y = top - scroll + 22 + 26;
            } else {
                int max = shownTrains;
                for (int i = 0; i < max; i++) {
                    LiveModels.TrainInfo info = trains.get(i);
                    LiveCardRows.Rows rows = LiveCardRows.train(trainStatus(info.state()),
                            info.nextPlatform(), tr("ymtrphone.trains.cars", info.cars()));
                    fill(c, x, y - 1, w, 29, st.buttonColor());
                    text(c, trim(c.font(), tr("ymtrphone.trains.next", info.nextStation()), w - 8), x + 4, y + 1, st.bodyColor());
                    text(c, trim(c.font(), rows.detail(), w - 8), x + 4, y + 10, st.subtleColor());
                    text(c, rows.formation(), x + 4, y + 19, st.subtleColor());
                    y += 31;
                }
                if (trains.size() > max) {
                    text(c, tr("ymtrphone.line.more_trains", trains.size() - max), x, y, st.subtleColor());
                    y += 10;
                }
            }
            y = Math.max(y, top - scroll + 22 + trainsHeight);
            text(c, tr("ymtrphone.line.stops"), x, y, st.titleColor());
            y += 11;
            for (int i = 0; i < route.stops().size(); i++) {
                TransitSnapshot.Stop stop = route.stops().get(i);
                TransitSnapshot.Station station = snapshot.station(stop.stationId());
                String name = station == null ? "#" + stop.stationId() : station.name();
                fill(c, x + 2, y + 4, 3, 3, color(route.color()));
                String line = name + (stop.passThrough() ? " · " + tr("ymtrphone.line.pass_through") : "");
                text(c, trim(c.font(), line, w - 8), x + 9, y + 1, stop.passThrough() ? st.subtleColor() : st.bodyColor());
                final long stationId = stop.stationId();
                addHotspot(x, y - 1, w, 15, () -> openStation(stationId));
                y += 16;
            }
        });
    }

    private void renderStations(PhoneCanvas c) {
        header(c, tr("ymtrphone.stations.title"), () -> go(Screen.HOME));
        search(c, c.y() + HEADER + 2, tr("ymtrphone.stations.search"));
        List<TransitSnapshot.Station> stations = filteredStations();
        int top = c.y() + HEADER + 16;
        scrollList(c, top, stations.size() * 23, () -> {
            if (snapshot.stations().isEmpty()) {
                paragraph(c, tr("ymtrphone.stations.empty"), c.x() + 4, top - scroll + 2, c.width() - 8, c.style().subtleColor());
            } else if (stations.isEmpty()) {
                text(c, tr("ymtrphone.stations.search_empty"), c.x() + 4, top - scroll + 2, c.style().subtleColor());
            }
            for (int i = 0; i < stations.size(); i++) {
                TransitSnapshot.Station station = stations.get(i);
                int ry = top - scroll + i * 23;
                if (ry + 22 < c.y() + HEADER || ry > c.y() + c.height()) continue;
                PhoneStyle st = c.style();
                boolean hover = c.hovered(c.x() + 4, ry, c.width() - 8, 22);
                fill(c, c.x() + 4, ry, c.width() - 8, 22, hover ? st.buttonHoverColor() : st.buttonColor());
                text(c, trim(c.font(), station.name(), c.width() - 16), c.x() + 8, ry + 3, st.bodyColor());
                text(c, tr("ymtrphone.station.zone", station.zone()), c.x() + 8, ry + 12, st.subtleColor());
                final long id = station.id();
                addHotspot(c.x() + 4, ry, c.width() - 8, 22, () -> openStation(id));
            }
        });
    }

    private void renderStation(PhoneCanvas c) {
        TransitSnapshot.Station station = snapshot.station(selectedStationId);
        if (station == null) {
            go(Screen.STATIONS);
            return;
        }
        header(c, trim(c.font(), station.name(), c.width() - 26), () -> go(Screen.STATIONS));
        PhoneStyle st = c.style();
        int x = c.x() + 4;
        int w = c.width() - 8;
        int top = c.y() + HEADER;
        boolean matching = dimension.equals(ClientState.arrivalsDimension()) && selectedStationId == ClientState.arrivalsStationId();
        List<LiveModels.Arrival> arrivals = matching ? ClientState.arrivals() : List.of();
        int status = matching ? ClientState.arrivalsStatus() : ClientState.STATUS_LOADING;
        boolean stale = matching && (ClientState.arrivalsStale() || status == ClientState.STATUS_TIMEOUT);
        int shownArrivals = Math.min(arrivals.size(), 10);
        int arrivalsHeight = 28 + (arrivals.isEmpty() ? 14
                : shownArrivals * 40 + (arrivals.size() > shownArrivals ? 10 : 0))
                + (stale ? 11 : 0);
        List<TransitSnapshot.Route> routes = snapshot.routesAtStation(selectedStationId);
        int contentH = 24 + arrivalsHeight + 24 + routes.size() * 25 + 8;
        scrollList(c, top, contentH, () -> {
            int y = top - scroll + 3;
            text(c, tr("ymtrphone.station.zone", station.zone()), x, y, st.subtleColor());
            y += 11;
            button(c, tr("ymtrphone.station.set_origin"), x, y, (w - 4) / 2, 13, true, () -> {
                originId = selectedStationId;
                go(Screen.PLANNER);
            });
            button(c, tr("ymtrphone.station.set_destination"), x + (w + 4) / 2, y, w - (w + 4) / 2, 13, true, () -> {
                destinationId = selectedStationId;
                go(Screen.PLANNER);
            });
            y += 17;
            text(c, tr("ymtrphone.station.arrivals"), x, y, st.titleColor());
            if (matching && ClientState.arrivalsUpdatedAt() > 0) {
                text(c, tr("ymtrphone.time.updated", updatedText(System.currentTimeMillis() - ClientState.arrivalsUpdatedAt())), x + w - 0, y, st.subtleColor(), true);
            }
            y += 11;
            if (stale) {
                text(c, tr("ymtrphone.station.arrivals_stale"), x, y, st.subtleColor());
                y += 11;
            }
            if (!matching || (status == ClientState.STATUS_LOADING && arrivals.isEmpty())) {
                text(c, tr("ymtrphone.common.loading"), x, y, st.subtleColor());
                y += 13;
            } else if (status != ClientState.STATUS_OK && status != ClientState.STATUS_LOADING && arrivals.isEmpty()) {
                text(c, tr("ymtrphone.station.arrivals_unavailable"), x, y, st.subtleColor());
                y += 13;
            } else if (arrivals.isEmpty()) {
                text(c, tr("ymtrphone.station.arrivals_empty"), x, y, st.subtleColor());
                y += 13;
            } else {
                int max = shownArrivals;
                for (int i = 0; i < max; i++) {
                    LiveModels.Arrival a = arrivals.get(i);
                    LiveCardRows.Rows rows = LiveCardRows.arrival(
                            a.platformName().isBlank() ? tr("ymtrphone.arrival.no_platform") : a.platformName(),
                            tr("ymtrphone.trains.cars", a.cars()));
                    fill(c, x, y, w, 38, st.buttonColor());
                    fill(c, x, y, 3, 38, color(a.color()));
                    TransitSnapshot.Route known = snapshot.route(a.routeId());
                    RouteLabel label = known == null ? RouteLabel.parse(a.routeName())
                            : new RouteLabel(known.name(), known.remark());
                    text(c, trim(c.font(), label.name() + " → " + a.destination(), w - 46), x + 6, y + 3, st.bodyColor());
                    text(c, trim(c.font(), withRemark(label.remark(), rows.detail()), w - 12), x + 6, y + 14, st.subtleColor());
                    text(c, rows.formation(), x + 6, y + 25, st.subtleColor());
                    String eta = etaText(a.etaSeconds());
                    text(c, eta, x + w - 3, y + 8, st.accentColor(), true);
                    y += 40;
                }
                if (arrivals.size() > max) {
                    text(c, tr("ymtrphone.station.more_arrivals", arrivals.size() - max), x, y, st.subtleColor());
                    y += 10;
                }
            }
            y = Math.max(y, top - scroll + 24 + arrivalsHeight);
            text(c, tr("ymtrphone.station.routes"), x, y, st.titleColor());
            y += 11;
            for (TransitSnapshot.Route route : routes) {
                fill(c, x, y - 1, w, 23, st.buttonColor());
                fill(c, x, y - 1, 3, 23, color(route.color()));
                text(c, trim(c.font(), route.name(), w - 8), x + 7, y + 2, st.bodyColor());
                text(c, trim(c.font(), routeMeta(route), w - 8), x + 7, y + 12, st.subtleColor());
                final long id = route.id();
                addHotspot(x, y - 1, w, 23, () -> openLine(id));
                y += 25;
            }
        });
    }

    private void renderPlanner(PhoneCanvas c) {
        header(c, tr("ymtrphone.planner.title"), () -> go(Screen.HOME));
        int x = c.x() + 4;
        int y = c.y() + HEADER + 4;
        int w = c.width() - 8;
        PhoneStyle st = c.style();
        fieldCard(c, "A", originId, x, y, w, () -> { go(Screen.PICK_ORIGIN); });
        y += 23;
        fieldCard(c, "B", destinationId, x, y, w, () -> { go(Screen.PICK_DESTINATION); });
        y += 26;
        if (originId != null && destinationId != null) {
            button(c, tr("ymtrphone.planner.swap"), x, y, (w - 4) / 2, 16, true, () -> {
                Long tmp = originId; originId = destinationId; destinationId = tmp;
            });
            button(c, tr("ymtrphone.planner.plan"), x + (w + 4) / 2, y, w - (w + 4) / 2, 16, true, this::startPlan);
        } else {
            button(c, tr("ymtrphone.planner.plan"), x, y, w, 16, false, () -> {});
        }
        y += 23;
        text(c, tr("ymtrphone.planner.preference"), x, y, st.subtleColor());
        y += 11;
        String pref = preference == RoutePlanner.Preference.RECOMMENDED
                ? tr("ymtrphone.planner.recommended") : tr("ymtrphone.planner.fewest");
        button(c, pref, x, y, w, 17, true, () -> {
            preference = preference == RoutePlanner.Preference.RECOMMENDED
                    ? RoutePlanner.Preference.FEWEST_TRANSFERS : RoutePlanner.Preference.RECOMMENDED;
        });
        y += 22;
        paragraph(c, tr("ymtrphone.planner.hint"), x, y, w, st.subtleColor());
    }

    private void fieldCard(PhoneCanvas c, String letter, Long stationId, int x, int y, int w, Runnable action) {
        PhoneStyle st = c.style();
        fill(c, x, y, w, 20, c.hovered(x, y, w, 20) ? st.buttonHoverColor() : st.buttonColor());
        text(c, letter, x + 4, y + 6, st.accentColor());
        TransitSnapshot.Station station = stationId == null ? null : snapshot.station(stationId);
        String name = station == null ? tr("ymtrphone.planner.choose") : station.name();
        text(c, trim(c.font(), name, w - 20), x + 13, y + 6, station == null ? st.subtleColor() : st.bodyColor());
        addHotspot(x, y, w, 20, action);
    }

    private void renderPicker(PhoneCanvas c, boolean origin) {
        header(c, tr(origin ? "ymtrphone.picker.origin" : "ymtrphone.picker.destination"), () -> go(Screen.PLANNER));
        search(c, c.y() + HEADER + 2, tr("ymtrphone.stations.search"));
        List<TransitSnapshot.Station> stations = filteredStations();
        int top = c.y() + HEADER + 16;
        scrollList(c, top, stations.size() * 21, () -> {
            if (snapshot.stations().isEmpty()) {
                paragraph(c, tr("ymtrphone.stations.empty"), c.x() + 4, top - scroll + 2, c.width() - 8, c.style().subtleColor());
            } else if (stations.isEmpty()) {
                text(c, tr("ymtrphone.stations.search_empty"), c.x() + 4, top - scroll + 2, c.style().subtleColor());
            }
            for (int i = 0; i < stations.size(); i++) {
                TransitSnapshot.Station station = stations.get(i);
                int ry = top - scroll + i * 21;
                if (ry + 20 < top || ry > c.y() + c.height()) continue;
                PhoneStyle st = c.style();
                fill(c, c.x() + 4, ry, c.width() - 8, 20, c.hovered(c.x() + 4, ry, c.width() - 8, 20) ? st.buttonHoverColor() : st.buttonColor());
                text(c, trim(c.font(), station.name(), c.width() - 16), c.x() + 8, ry + 6, st.bodyColor());
                final long id = station.id();
                addHotspot(c.x() + 4, ry, c.width() - 8, 20, () -> {
                    if (origin) originId = id; else destinationId = id;
                    go(Screen.PLANNER);
                });
            }
        });
    }

    private void startPlan() {
        if (planning || originId == null || destinationId == null) return;
        final long from = originId;
        final long to = destinationId;
        final TransitSnapshot forPlan = snapshot;
        final RoutePlanner.Preference pref = preference;
        final int generation = ++planGeneration;
        planning = true;
        planFailed = false;
        journey = null;
        CompletableFuture.supplyAsync(() -> RoutePlanner.plan(forPlan, from, to, pref), PLANNER_EXECUTOR)
                .whenComplete((result, error) -> Minecraft.getInstance().execute(() -> {
                    if (generation != planGeneration) return;
                    planning = false;
                    screen = Screen.RESULTS;
                    scroll = 0;
                    if (error != null || result == null || result.isEmpty()) {
                        planFailed = true;
                        journey = null;
                    } else {
                        journey = result.get();
                        planFailed = false;
                    }
                }));
    }

    private void renderResults(PhoneCanvas c) {
        header(c, tr("ymtrphone.planner.results"), () -> go(Screen.PLANNER));
        int top = c.y() + HEADER;
        int x = c.x() + 4;
        int w = c.width() - 8;
        PhoneStyle st = c.style();
        if (planning) {
            text(c, tr("ymtrphone.planner.checking"), x, top + 6, st.subtleColor());
            return;
        }
        if (planFailed || journey == null) {
            int messageBottom = paragraph(c, tr("ymtrphone.planner.no_route"), x, top + 5, w, st.bodyColor());
            button(c, tr("ymtrphone.planner.retry"), x, Math.max(top + 32, messageBottom + 6),
                    w, 17, true, () -> go(Screen.PLANNER));
            return;
        }
        if (journey.legs().isEmpty()) {
            paragraph(c, tr("ymtrphone.planner.same"), x, top + 5, w, st.bodyColor());
            return;
        }
        List<String> summaryLines = summaryLines(journey, w, c);
        List<String> noteLines = TextWrap.wrap(tr("ymtrphone.planner.estimate_note"), w, c.font()::width);
        int legCount = journey.legs().size();
        int contentH = 4 + summaryLines.size() * 10 + 3 + noteLines.size() * 10 + 8
                + legCount * 46 + Math.max(0, legCount - 1) * 12 + 6;
        scrollList(c, top, contentH, () -> {
            int y = top - scroll + 4;
            for (String line : summaryLines) {
                text(c, line, x, y, st.titleColor());
                y += 10;
            }
            y += 3;
            for (String line : noteLines) {
                text(c, line, x, y, st.subtleColor());
                y += 10;
            }
            y += 8;
            for (int i = 0; i < journey.legs().size(); i++) {
                RoutePlanner.Leg leg = journey.legs().get(i);
                TransitSnapshot.Route route = snapshot.route(leg.routeId());
                TransitSnapshot.Station board = snapshot.station(leg.boardStationId());
                TransitSnapshot.Station alight = snapshot.station(leg.alightStationId());
                fill(c, x, y, w, 43, st.buttonColor());
                if (route != null) fill(c, x, y, 3, 43, color(route.color()));
                String line = route == null ? "#" + leg.routeId() : route.name();
                text(c, trim(c.font(), line + " · " + direction(route, leg), w - 10), x + 7, y + 3, st.titleColor());
                String path = (board == null ? "?" : board.name()) + " → " + (alight == null ? "?" : alight.name());
                text(c, trim(c.font(), path, w - 10), x + 7, y + 14, st.bodyColor());
                String meta = tr("ymtrphone.planner.leg_meta", leg.stops(), minutes(leg.seconds()));
                if (route != null) meta = withRemark(route, meta);
                text(c, trim(c.font(), meta, w - 10), x + 7, y + 25, st.subtleColor());
                final long boardId = leg.boardStationId();
                addHotspot(x, y, w, 43, () -> openStation(boardId));
                y += 46;
                if (i < journey.legs().size() - 1) {
                    text(c, tr("ymtrphone.planner.transfer_here"), x + 4, y + 1, st.accentColor());
                    y += 12;
                }
            }
        });
    }

    private List<String> summaryLines(RoutePlanner.Journey journey, int width, PhoneCanvas c) {
        List<String> parts = List.of(
                tr("ymtrphone.planner.summary_stops", journey.stops()),
                tr("ymtrphone.planner.summary_transfers", journey.transfers()),
                minutes(journey.seconds()));
        return TextWrap.flow(parts, " · ", width, c.font()::width);
    }

    private String direction(TransitSnapshot.Route route, RoutePlanner.Leg leg) {
        if (route == null) return "";
        if (route.circular()) return tr("ymtrphone.lines.loop");
        List<TransitSnapshot.Stop> stops = route.stops();
        if (stops.isEmpty()) return "";
        long stationId = leg.direction() > 0 ? stops.get(stops.size() - 1).stationId() : stops.get(0).stationId();
        TransitSnapshot.Station station = snapshot.station(stationId);
        return tr("ymtrphone.line.to", station == null ? "?" : station.name());
    }

    private void header(PhoneCanvas c, String title, Runnable back) {
        int y = c.y() + 2;
        PhoneStyle st = c.style();
        fill(c, c.x() + 2, y, 15, 11, c.hovered(c.x() + 2, y, 15, 11) ? st.buttonHoverColor() : st.buttonColor());
        text(c, "<", c.x() + 8, y + 2, st.titleColor());
        addHotspot(c.x() + 2, y, 15, 11, () -> { inputFocused = false; back.run(); });
        text(c, trim(c.font(), title, c.width() - 24), c.x() + 21, y + 2, st.titleColor());
    }

    private void search(PhoneCanvas c, int y, String placeholder) {
        int x = c.x() + 4;
        int w = c.width() - 8;
        PhoneStyle st = c.style();
        fill(c, x, y, w, 12, inputFocused ? st.buttonHoverColor() : st.buttonColor());
        String shown = input.isEmpty() && !inputFocused ? placeholder : (input.isEmpty() ? "|" : input + (inputFocused ? "|" : ""));
        text(c, trim(c.font(), shown, w - 5), x + 3, y + 2, input.isEmpty() && !inputFocused ? st.subtleColor() : st.bodyColor());
        addHotspot(x, y, w, 12, () -> inputFocused = true);
    }

    private void button(PhoneCanvas c, String label, int x, int y, int w, int h, boolean enabled, Runnable action) {
        PhoneStyle st = c.style();
        boolean hover = enabled && c.hovered(x, y, w, h);
        fill(c, x, y, w, h, !enabled ? st.buttonDisabledColor() : hover ? st.buttonHoverColor() : st.buttonColor());
        String shown = trim(c.font(), label, Math.max(0, w - 4));
        text(c, shown, x + (w - c.font().width(shown)) / 2, y + (h - 8) / 2, enabled ? st.titleColor() : st.buttonDisabledTextColor());
        if (enabled) addHotspot(x, y, w, h, () -> { inputFocused = false; action.run(); });
    }

    private void scrollList(PhoneCanvas c, int top, int contentH, Runnable body) {
        int viewportH = Math.max(0, c.y() + c.height() - top);
        maxScroll = Math.max(0, contentH - viewportH);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        HitRect previous = hitClip;
        hitClip = new HitRect(c.x(), top, c.width(), viewportH);
        try {
            c.clipped(c.x(), top, c.width(), viewportH, body);
        } finally {
            hitClip = previous;
        }
    }

    private int paragraph(PhoneCanvas c, String value, int x, int y, int width, int color) {
        for (String line : TextWrap.wrap(value, Math.max(10, width), c.font()::width)) {
            c.graphics().drawString(c.font(), line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    private void text(PhoneCanvas c, String value, int x, int y, int color) {
        c.graphics().drawString(c.font(), value, x, y, color, false);
    }

    private void text(PhoneCanvas c, String value, int rightOrX, int y, int color, boolean rightAligned) {
        int x = rightAligned ? rightOrX - c.font().width(value) : rightOrX;
        c.graphics().drawString(c.font(), value, x, y, color, false);
    }

    private void fill(PhoneCanvas c, int x, int y, int w, int h, int color) {
        c.graphics().fill(x, y, x + w, y + h, color);
    }

    private void addHotspot(int x, int y, int w, int h, Runnable action) {
        HitRect visible = new HitRect(x, y, w, h).intersect(hitClip);
        if (!visible.isEmpty()) {
            hotspots.add(visible, action);
        }
    }

    private static int color(int rgb) {
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }

    private static String trim(Font font, String value, int width) {
        if (width <= 0) return "";
        if (font.width(value) <= width) return value;
        String ellipsis = "…";
        int ellipsisWidth = font.width(ellipsis);
        if (ellipsisWidth > width) return "";
        int end = value.length();
        while (end > 0 && font.width(value.substring(0, end)) + ellipsisWidth > width) {
            end--;
            if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        }
        return value.substring(0, end) + ellipsis;
    }

    private String modeName(String mode) {
        return switch (mode) {
            case "train" -> tr("ymtrphone.mode.train");
            case "boat" -> tr("ymtrphone.mode.boat");
            case "cable_car" -> tr("ymtrphone.mode.cable_car");
            case "airplane" -> tr("ymtrphone.mode.airplane");
            default -> mode;
        };
    }

    private String trainStatus(int state) {
        return switch (state) {
            case 0 -> tr("ymtrphone.trains.running");
            case 1 -> tr("ymtrphone.trains.stopped");
            case 2 -> tr("ymtrphone.trains.manual");
            case 3 -> tr("ymtrphone.trains.held");
            default -> "";
        };
    }

    private String routeMeta(TransitSnapshot.Route route) {
        return withRemark(route, modeName(route.mode())
                + (route.circular() ? " · " + tr("ymtrphone.lines.loop") : ""));
    }

    private static String withRemark(TransitSnapshot.Route route, String details) {
        return withRemark(route.remark(), details);
    }

    private static String withRemark(String remark, String details) {
        return remark.isEmpty() ? details : remark + " · " + details;
    }

    private String etaText(int seconds) {
        ArrivalTiming.Reading reading = ArrivalTiming.describe(seconds);
        return switch (reading.band()) {
            case ARRIVED -> tr("ymtrphone.time.arrived");
            case IMMINENT -> tr("ymtrphone.time.arriving");
            case UNDER_MINUTE -> tr("ymtrphone.time.under_minute");
            case MINUTES -> tr("ymtrphone.time.minutes", reading.minutes());
        };
    }

    private String minutes(int seconds) {
        if (seconds < 60) return tr("ymtrphone.time.less_minute");
        return tr("ymtrphone.time.minutes", (seconds + 59) / 60);
    }

    private String updatedText(long ageMillis) {
        long seconds = Math.max(0, ageMillis / 1000);
        if (seconds < 1) return tr("ymtrphone.time.just_now");
        return tr("ymtrphone.time.seconds_ago", seconds);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (hotspots.click(mouseX, mouseY, viewSignature())) return true;
        if (inputFocused) {
            inputFocused = false;
            invalidateHotspots();
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (amount == 0) return false;
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(amount * 24)));
        invalidateHotspots();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!inputFocused) return false;
        if (keyCode == 259) { // backspace
            if (!input.isEmpty()) {
                int cut = input.offsetByCodePoints(input.length(), -1);
                input = input.substring(0, cut);
                scroll = 0;
                invalidateHotspots();
            }
            return true;
        }
        if (keyCode == 257 || keyCode == 335) { // enter
            inputFocused = false;
            invalidateHotspots();
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(int codePoint, int modifiers) {
        if (!inputFocused) return false;
        if (codePoint >= 32 && !Character.isISOControl(codePoint) && input.codePointCount(0, input.length()) < 32) {
            input += new String(Character.toChars(codePoint));
            scroll = 0;
            invalidateHotspots();
        }
        return true;
    }

    @Override
    public boolean capturesKeyboard() {
        return inputFocused;
    }

    @Override
    public boolean onBack() {
        if (inputFocused) {
            inputFocused = false;
            invalidateHotspots();
            return true;
        }
        if (screen == Screen.HOME) return false;
        switch (screen) {
            case TOPUP, LINES, STATIONS, PLANNER -> go(Screen.HOME);
            case LINE -> go(Screen.LINES);
            case STATION -> go(Screen.STATIONS);
            case PICK_ORIGIN, PICK_DESTINATION -> go(Screen.PLANNER);
            case RESULTS -> go(Screen.PLANNER);
            default -> go(Screen.HOME);
        }
        return true;
    }
}
