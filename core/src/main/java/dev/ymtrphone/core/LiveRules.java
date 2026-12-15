package dev.ymtrphone.core;

import java.util.List;

/** Pure selection rules for the live arrival and online-train projections. */
public final class LiveRules {
    private LiveRules() {}

    /**
     * A stop as seen on a train's actual simulation path, in the order the train will traverse it.
     *
     * @param platform whether the stop belongs to a platform (rather than a siding)
     * @param servingStop whether YMTR stops the train here (the route terminal also counts)
     * @param passThrough whether the stop is configured not to open its doors
     */
    public record PathStop(boolean platform, boolean servingStop, boolean passThrough) {}

    /** Whether a schedule entry belongs to a route served at this station. */
    public static boolean arrivalInRange(int stationIndex, int stopCount) {
        return stopCount > 0 && stationIndex >= 0 && stationIndex < stopCount;
    }

    /**
     * Returns the first platform after the current path position where passengers can board,
     * or -1 when the remaining path has no such stop.
     */
    public static int nextBoardingStopIndex(List<PathStop> path, int currentIndex) {
        if (path == null || path.isEmpty()) {
            return -1;
        }
        for (int i = Math.max(0, currentIndex); i < path.size(); i++) {
            PathStop stop = path.get(i);
            if (stop != null && stop.platform() && stop.servingStop() && !stop.passThrough()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * A train path normally carries the flag copied from its route stop. Some already-saved paths
     * do not, so consult the current route's matching stop settings as well. A stop is only
     * treated as boarding when neither source marks it as pass-through.
     *
     * @param pathPassThrough the flag on this particular path entry
     * @param routeFlags the flags of matching stops on the current route (empty when not listed)
     */
    public static boolean isPassThroughStop(boolean pathPassThrough, List<Boolean> routeFlags) {
        if (pathPassThrough) {
            return true;
        }
        if (routeFlags == null || routeFlags.isEmpty()) {
            return false;
        }
        for (Boolean routeFlag : routeFlags) {
            if (!Boolean.TRUE.equals(routeFlag)) {
                return false;
            }
        }
        return true;
    }
}
