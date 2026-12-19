import com.fensoft.echopanel.DashboardUrl;

public final class DashboardUrlTest {
    private static void same(String expected, String input) {
        if (!expected.equals(DashboardUrl.normalize(input))) throw new AssertionError(input);
    }
    private static void rejected(String input) {
        try { DashboardUrl.normalize(input); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Accepted invalid URL: " + input);
    }
    public static void main(String[] args) {
        same("", "   ");
        same("http://homeassistant.local:8123", " http://homeassistant.local:8123 ");
        same("https://ha.example/dashboard/tablet?x=1#view", "https://ha.example/dashboard/tablet?x=1#view");
        same("http://192.168.1.10:8123/lovelace", "http://192.168.1.10:8123/lovelace");
        rejected("homeassistant.local:8123"); rejected("javascript:alert(1)");
        rejected("file:///system/build.prop"); rejected("content://settings");
        rejected("https://user:password@ha.example"); rejected("http://");
        rejected("https://bad host/path"); rejected("https://ha.example:99999");
        if (!DashboardUrl.resume("http://ha:8123", "http://ha:8123", "http://ha:8123/dashboard/room#view").equals("http://ha:8123/dashboard/room#view")) throw new AssertionError();
        if (!DashboardUrl.resume("http://ha:8123", "http://old:8123", "http://ha:8123/room").equals("http://ha:8123")) throw new AssertionError();
        if (!DashboardUrl.resume("http://ha:8123", "http://ha:8123", "https://other/path").equals("http://ha:8123")) throw new AssertionError();
        if (!DashboardUrl.resume("http://ha:8123", "http://ha:8123", "http://ha:8123/auth/authorize?code=x").equals("http://ha:8123")) throw new AssertionError();
        if (!DashboardUrl.resume("", "http://ha", "http://ha/page").equals("")) throw new AssertionError();
        System.out.println("PASS: dashboard URL validation and resume selection (17 checks)");
    }
}
