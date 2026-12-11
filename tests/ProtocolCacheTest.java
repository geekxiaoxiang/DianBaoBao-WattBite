import com.dianbaobao.app.ProtocolCache;

public final class ProtocolCacheTest {
    private static void equal(Object expected,Object actual){
        if(!java.util.Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);
    }
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        ProtocolCache cache=new ProtocolCache();
        equal(null,cache.observe(0,0));
        ProtocolCache.Probe first=cache.observe(1,1000);
        check(first!=null);
        equal(null,cache.observe(1,2000)); // never run two probes for one observed session
        check(cache.complete(first,"USB PD PPS"));
        equal("USB PD PPS",cache.label());
        equal(null,cache.observe(1,15999));
        ProtocolCache.Probe retry=cache.observe(1,16000);
        check(retry!=null);
        cache.observe(0,17000);
        equal(null,cache.label());
        check(!cache.complete(retry,"USB PD PPS")); // unplug invalidates late reads
        ProtocolCache.Probe wired=cache.observe(1,18000);
        ProtocolCache.Probe wireless=cache.observe(4,19000);
        check(!cache.complete(wired,"QC 3"));
        check(cache.complete(wireless,null)); // no protocol means power fallback
        equal(null,cache.label());
        ProtocolCache.Probe again=cache.observe(4,34000);
        check(cache.complete(again,"USB PD"));
        ProtocolCache.Probe afterGap=cache.observe(4,125001);
        check(afterGap!=null);equal(null,cache.label());
        check(!cache.complete(again,"USB PD"));
        check(cache.complete(afterGap,"QC"));
        ProtocolCache.Probe afterClockReset=cache.observe(4,1);
        check(afterClockReset!=null);equal(null,cache.label());
        System.out.println("Protocol probe interval, source changes, unplug, stale results and clock-reset checks passed.");
    }
}
