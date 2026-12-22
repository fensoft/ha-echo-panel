package com.fensoft.echopanel;

import java.util.regex.*;

/** Fire OS CPU reports are cached. Count each completed interval only once. */
public final class HdsGuard {
    private static final Pattern WINDOW=Pattern.compile(
        "CPU usage from (\\d+)ms to (\\d+)ms ago \\(([^)]+)\\)");
    private static final Pattern HDS=Pattern.compile(
        "(?m)^\\s*(\\d+(?:\\.\\d+)?)% \\d+/com\\.amazon\\.knight\\.hds:");
    private String previous="";
    private long hot, until, lastEnd;
    public volatile int percent=-1;

    public synchronized long remaining(long now) { return Math.max(0, until-now); }

    public synchronized void pause(long now) {
        until=now+300000;
        hot=0;
    }

    public synchronized boolean sample(long now, String report) {
        Matcher window=WINDOW.matcher(report);
        if (!window.find()) {
            percent=-1;
            hot=0;
            return false;
        }
        long age=Long.parseLong(window.group(2));
        long start=now-Long.parseLong(window.group(1));
        long end=now-age;
        if (age>30000 || end<=start) {
            percent=-1;
            return false;
        }
        Matcher hds=HDS.matcher(report);
        percent=hds.find() ? (int)Double.parseDouble(hds.group(1)) : 0;
        if (previous.equals(window.group(3))) return false;
        previous=window.group(3);
        if (start<until || percent<90) {
            hot=0;
            return false;
        }
        if (Math.abs(start-lastEnd)>2000) hot=0;
        lastEnd=end;
        hot+=end-start;
        if (hot<60000) return false;
        pause(now);
        return true;
    }
}
