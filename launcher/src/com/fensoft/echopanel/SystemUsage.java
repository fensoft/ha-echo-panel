package com.fensoft.echopanel;

public final class SystemUsage {
    private SystemUsage() {}
    public static long[] parseCpu(String line) {
        if (line == null) throw new IllegalArgumentException("Missing CPU counters");
        String[] parts = line.trim().split("\\s+");
        if (parts.length < 5 || !parts[0].equals("cpu")) throw new IllegalArgumentException("Not aggregate CPU");
        long total = 0;
        for (int i = 1; i < Math.min(parts.length, 9); i++) total += Long.parseLong(parts[i]);
        long idle = Long.parseLong(parts[4]) + (parts.length > 5 ? Long.parseLong(parts[5]) : 0);
        return new long[] {total, idle};
    }
    public static int cpuPercent(long[] previous, long[] current) {
        if (previous == null || current == null) return -1;
        long elapsed = current[0] - previous[0];
        long idle = current[1] - previous[1];
        if (elapsed <= 0 || idle < 0 || idle > elapsed) return -1;
        return (int) Math.round(100.0 * (elapsed - idle) / elapsed);
    }
    public static int ramPercent(long total, long available) {
        if (total <= 0 || available < 0 || available > total) return -1;
        return (int) Math.round(100.0 * (total - available) / total);
    }
}
