package dev.ymtrphone.core;

/**
 * Parsed YMTR display name. YMTR uses the first {@code ||} to separate the route's
 * name from its note; the note is not part of the name and must not be discarded.
 */
public record RouteLabel(String name, String remark) {
    public RouteLabel {
        name = normalize(name);
        remark = normalize(remark);
    }

    public static RouteLabel parse(String raw) {
        if (raw == null) {
            return new RouteLabel("", "");
        }
        int separator = raw.indexOf("||");
        if (separator < 0) {
            return new RouteLabel(raw, "");
        }
        return new RouteLabel(raw.substring(0, separator), raw.substring(separator + 2));
    }

    /** Uses the route number or id when YMTR supplied no primary name, keeping its note. */
    public RouteLabel withFallbackName(String fallback) {
        return name.isEmpty() ? new RouteLabel(fallback, remark) : this;
    }

    /** The single-line form for compact locations such as an arrival card. */
    public String compact() {
        if (name.isEmpty()) {
            return remark;
        }
        return remark.isEmpty() ? name : name + " · " + remark;
    }

    /** YMTR's spelling of the label, so a receiver can keep the note separate from the name. */
    public String toYmtrName() {
        return remark.isEmpty() ? name : name + "||" + remark;
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('|', ' ').replaceAll("\\s+", " ").trim();
    }
}
