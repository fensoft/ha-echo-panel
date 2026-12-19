package com.fensoft.echopanel;

public final class DashboardUrl {
    private DashboardUrl() {}
    public static String resume(String configured, String savedBase, String page) {
        if (configured.isEmpty() || !configured.equals(savedBase)) return configured;
        try {
            java.net.URI base = new java.net.URI(normalize(configured));
            java.net.URI target = new java.net.URI(normalize(page));
            int basePort=base.getPort()<0?("https".equalsIgnoreCase(base.getScheme())?443:80):base.getPort();
            int targetPort=target.getPort()<0?("https".equalsIgnoreCase(target.getScheme())?443:80):target.getPort();
            String path=target.getPath();
            if (base.getScheme().equalsIgnoreCase(target.getScheme())
                    && base.getHost().equalsIgnoreCase(target.getHost()) && basePort==targetPort
                    && path!=null && !path.equals("/auth") && !path.startsWith("/auth/")) return target.toString();
        } catch (Exception ignored) {}
        return configured;
    }
    public static String normalize(String value) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) return "";
        try {
            java.net.URI uri = new java.net.URI(text);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getPort() == 0 || uri.getPort() > 65535) throw new IllegalArgumentException();
            return text;
        } catch (java.net.URISyntaxException | IllegalArgumentException error) {
            throw new IllegalArgumentException("Saisissez une adresse http:// ou https:// sans identifiants intégrés.");
        }
    }
}
