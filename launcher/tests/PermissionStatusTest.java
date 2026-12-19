import com.fensoft.echopanel.PermissionStatus;
import java.util.Arrays;

public final class PermissionStatusTest {
 public static void main(String[] args) {
  expect(false, PermissionStatus.granted(new int[]{0},0));
  expect(true, PermissionStatus.granted(new int[]{2},0));
  expect(false, PermissionStatus.granted(new int[]{1},0));
  expect(null, PermissionStatus.granted(null,0));
  expect(null, PermissionStatus.granted(new int[]{2},1));
  expect(true, PermissionStatus.systemReadOnly(Arrays.asList("dev /system ext4 ro,seclabel 0 0")));
  expect(false, PermissionStatus.systemReadOnly(Arrays.asList("dev /system ext4 rw,seclabel 0 0")));
  expect(null, PermissionStatus.systemReadOnly(Arrays.asList("dev /system_ext ext4 ro 0 0")));
  expect(null, PermissionStatus.systemReadOnly(Arrays.asList("dev /system ext4 errors=remount-ro 0 0")));
  expect(null, PermissionStatus.systemReadOnly(Arrays.asList("invalid")));
  System.out.println("PASS: 10 permission and mount-state checks");
 }
 private static void expect(Boolean wanted,Boolean actual) {
  if(!java.util.Objects.equals(wanted,actual))throw new AssertionError("Expected "+wanted+", got "+actual);
 }
}
