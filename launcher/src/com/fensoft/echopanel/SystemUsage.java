package com.fensoft.echopanel;

public final class SystemUsage {
    private SystemUsage() {}
    public static double liveWebCpu(int pid,int sampledPid,long age,int used,int elapsed,int cores) {
        if (pid<=0 || pid!=sampledPid || age<0 || age>20000 || used<0 ||
                elapsed<=0 || elapsed>1500 || cores<=0) return -1;
        return Math.min(100, Math.round(1000.0*used/elapsed/cores)/10.0);
    }
    public static long reportAge(String report) {
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "CPU usage from \\d+ms to (\\d+)ms ago").matcher(report);
        return m.find() ? Long.parseLong(m.group(1)) : -1;
    }

    public static double webCpu(String report, int pid, int cores) {
        long age=reportAge(report);
        if (pid<=0 || cores<=0 || age<0 || age>600000) return -1;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "(?m)^\\s*(\\d+(?:\\.\\d+)?)% "+pid+"/[^\\s]+:sandboxed_process\\d+:").matcher(report);
        if (!m.find()) return -1;
        return Math.min(100, Math.round(Double.parseDouble(m.group(1))*10/cores)/10.0);
    }
    /** Fire OS 7.1 display power state uses an integer backlight scale of 0..255. */
    public static Integer displayBrightness(String dump) {
        if (dump == null) return null;
        java.util.regex.Matcher value = java.util.regex.Pattern.compile(
                "(?m)^\\s*mScreenBrightness=(\\d+)\\s*$").matcher(dump);
        if (!value.find()) return null;
        try {
            int raw = Integer.parseInt(value.group(1));
            return raw <= 255 ? Math.round(raw * 100f / 255f) : null;
        } catch (NumberFormatException ignored) { return null; }
    }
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
