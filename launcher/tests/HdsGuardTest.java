import com.fensoft.echopanel.HdsGuard;

public class HdsGuardTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static String report(long duration, long age, String id, int cpu) {
        return "Load: 12\nCPU usage from "+(duration+age)+"ms to "+age+"ms ago (start to "+id+"):\n"
            +"  101% 5/com.amazon.knight.hds.other: 100% user\n"
            +"  "+cpu+"% 954/com.amazon.knight.hds: 87% user\n";
    }
    public static void main(String[] args) {
        HdsGuard guard=new HdsGuard();
        check(!guard.sample(100000,report(30000,0,"a",100)));
        check(!guard.sample(110000,report(30000,10000,"a",100)));
        check(!guard.sample(130000,report(30000,0,"b",10)));
        check(!guard.sample(190000,report(60000,0,"c",89)));
        check(guard.sample(250000,report(60000,0,"d",90)));
        check(guard.remaining(549999)==1 && guard.remaining(550000)==0);
        check(!guard.sample(550000,report(60000,300000,"d",90)));
        check(!guard.sample(560000,report(310000,0,"e",100)));
        check(!guard.sample(570000,"Permission Denial"));
        check(guard.percent==-1);
        check(guard.sample(950000,report(380000,0,"f",101)));
        guard.pause(1000000);
        check(guard.remaining(1299999)==1 && guard.remaining(1300000)==0);
        System.out.println("HdsGuard OK");
    }
}
