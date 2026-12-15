package dev.ymtrphone.client;

/** Field rows for live-data cards; names may be trimmed for width, the formation has its own row. */
final class LiveCardRows {
    record Rows(String detail, String formation) {}

    private LiveCardRows() {}

    static Rows train(String state, String platform, String formation) {
        return new Rows(state + " · " + platform, formation);
    }

    static Rows arrival(String platform, String formation) {
        return new Rows(platform, formation);
    }
}
