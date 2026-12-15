package dev.ymtrphone.client;

import com.november.mcphone.api.MCphoneApi;

/** Kept free of direct YMTR type references so the server can load this class safely. */
public final class YmtrSupport {
    public static final String YMTR_MARKER = "mtr.webdashboard.WebDashboardDataService";

    private YmtrSupport() {}

    public static boolean isAvailable() {
        if (MCphoneApi.VERSION < 7) {
            return false;
        }
        try {
            Class.forName(YMTR_MARKER, false, YmtrSupport.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
