package com.fensoft.echopanel;

import java.util.Locale;

public final class Catalog {
    private Catalog() {}
    public static boolean matches(String query, String... fields) {
        String needle = query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return true;
        for (String field : fields) {
            if (field != null && field.toLowerCase(Locale.ROOT).contains(needle)) return true;
        }
        return false;
    }
    public static String restriction(boolean appEnabled, boolean activityEnabled,
            boolean exported, boolean permissionGranted) {
        if (!appEnabled) return "Application désactivée";
        if (!activityEnabled) return "Activité désactivée";
        if (!exported) return "Activité privée";
        if (!permissionGranted) return "Autorisation requise";
        return "";
    }
}
