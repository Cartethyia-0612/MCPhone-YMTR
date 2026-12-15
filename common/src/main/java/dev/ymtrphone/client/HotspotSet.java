package dev.ymtrphone.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Hit regions from the last rendered page state.
 *
 * <p>Regions are deliberately discarded when the page state used to lay them out has changed.
 * Waiting for the next frame is safer than dispatching an action from a stale row.
 */
final class HotspotSet {
    private record Target(HitRect bounds, Runnable action) {}

    private final List<Target> targets = new ArrayList<>();
    private Object renderedState;

    void clear() {
        targets.clear();
        renderedState = null;
    }

    void add(HitRect bounds, Runnable action) {
        if (bounds != null && !bounds.isEmpty()) {
            targets.add(new Target(bounds, action));
        }
    }

    void rendered(Object state) {
        renderedState = state;
    }

    boolean click(double x, double y, Object currentState) {
        if (renderedState == null || currentState == null || !renderedState.equals(currentState)) {
            clear();
            return false;
        }
        for (int i = targets.size() - 1; i >= 0; i--) {
            Target target = targets.get(i);
            if (target.bounds().contains(x, y)) {
                clear();
                target.action().run();
                return true;
            }
        }
        return false;
    }
}
