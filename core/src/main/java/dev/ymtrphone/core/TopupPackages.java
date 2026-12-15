package dev.ymtrphone.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** The ten emerald packages used by YMTR's ticket machine. */
public final class TopupPackages {
    public record TopupPackage(int index, int emeralds, int credit) {}

    private static final List<TopupPackage> ALL;

    static {
        List<TopupPackage> packages = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int emeralds = 1 << i;
            int credit = Math.toIntExact((long) emeralds * (10 + i));
            packages.add(new TopupPackage(i, emeralds, credit));
        }
        ALL = Collections.unmodifiableList(packages);
    }

    private TopupPackages() {}

    public static List<TopupPackage> all() {
        return ALL;
    }

    public static Optional<TopupPackage> find(int index) {
        return index >= 0 && index < ALL.size() ? Optional.of(ALL.get(index)) : Optional.empty();
    }
}
