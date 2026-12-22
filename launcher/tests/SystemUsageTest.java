import com.fensoft.echopanel.SystemUsage;
import java.util.Arrays;

public final class SystemUsageTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        String report="CPU usage from 25000ms to 1000ms ago (start to end):\n"
            +"  99% 171/com.amazon.webview.chromium:sandboxed_process0: other\n"
            +"  25.2% 71/com.amazon.webview.chromium:sandboxed_process0: ours\n";
        check(SystemUsage.webCpu(report,71,4)==6.3, "Only our renderer, normalized to device capacity");
        check(SystemUsage.webCpu(report,1,4)==-1, "Missing renderer is not idle");
        check(SystemUsage.webCpu(report.replace("1000ms","610000ms"),71,4)==-1, "Expired report");
        check(SystemUsage.webCpu("",71,4)==-1, "No CPU permission");
        check(SystemUsage.webCpu(report.replace("25.2%", "+0%"),71,4)==-1, "New process has no interval");
        check(SystemUsage.liveWebCpu(71,71,1000,1000,1000,4)==25.0, "One busy core");
        check(SystemUsage.liveWebCpu(71,72,1000,1000,1000,4)==-1, "Unrelated renderer");
        check(SystemUsage.liveWebCpu(71,71,21000,1000,1000,4)==-1, "Expired sample");
        check(Arrays.equals(new long[]{200, 125}, SystemUsage.parseCpu("cpu  30 10 20 100 25 5 5 5 99 99")),
                "Guest fields must not be double counted; iowait is not busy CPU");
        check(SystemUsage.cpuPercent(new long[]{100, 40}, new long[]{200, 65}) == 75, "CPU interval delta");
        check(SystemUsage.cpuPercent(null, new long[]{200, 65}) == -1, "First reading has no interval");
        check(SystemUsage.cpuPercent(new long[]{200, 65}, new long[]{200, 65}) == -1, "No elapsed ticks");
        check(SystemUsage.cpuPercent(new long[]{200, 65}, new long[]{100, 40}) == -1, "Reset counters");
        check(SystemUsage.ramPercent(1000, 250) == 75, "Available memory includes reclaimable cache");
        check(SystemUsage.ramPercent(0, 0) == -1, "Unknown total must not divide by zero");
        try { SystemUsage.parseCpu("cpu0 1 2 3 4"); throw new AssertionError("Per-core line accepted"); }
        catch (IllegalArgumentException expected) {}
        check(SystemUsage.displayBrightness("  mScreenBrightness=141\n") == 55, "Actual display brightness");
        check(SystemUsage.displayBrightness("mScreenBrightness=0\n") == 0, "Screen off");
        check(SystemUsage.displayBrightness("mScreenBrightness=255\n") == 100, "Maximum brightness");
        check(SystemUsage.displayBrightness("mScreenBrightness=256\n") == null, "Reject unsupported scale");
        check(SystemUsage.displayBrightness("screenBrightness=90\nmScreenBrightnessDozeConfig=1") == null, "Do not read target or configuration values");
        check(SystemUsage.displayBrightness("Permission Denial") == null, "Missing permission is not zero");
        check(SystemUsage.displayBrightness("mScreenBrightness=0.5") == null, "Reject floating point scale");
        System.out.println("PASS: CPU/RAM and actual display brightness parsing");
    }
}
