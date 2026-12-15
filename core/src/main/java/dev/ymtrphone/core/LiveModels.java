package dev.ymtrphone.core;

import java.util.List;

public final class LiveModels {
    private LiveModels() {}

    public record Arrival(long routeId, String routeName, String destination, String platformName,
                          int color, int etaSeconds, int cars) {}

    public record TrainInfo(String nextStation, String nextPlatform, int cars, int state) {}

    public record Arrivals(List<Arrival> arrivals) {
        public Arrivals { arrivals = List.copyOf(arrivals); }
    }

    public record Trains(List<TrainInfo> trains) {
        public Trains { trains = List.copyOf(trains); }
    }
}
