package com.dianbaobao.app;

/** Bounded protocol probing with source/session checks for asynchronous results. */
public final class ProtocolCache {
    public static final long PROBE_INTERVAL_MS = 15000, SESSION_GAP_MS = 90000;
    public static final class Probe {
        public final int source;
        private final long generation;
        private Probe(int source,long generation){this.source=source;this.generation=generation;}
    }
    private int source;
    private long generation, lastObserved=-1, lastProbe=-1;
    private boolean inFlight;
    private String label;

    public synchronized Probe observe(int plugged,long elapsed) {
        if(plugged!=source||lastObserved<0||elapsed<lastObserved||elapsed-lastObserved>SESSION_GAP_MS) {
            source=plugged;generation++;label=null;inFlight=false;lastProbe=-1;
        }
        lastObserved=elapsed;
        if(plugged==0||inFlight||(lastProbe>=0&&elapsed-lastProbe<PROBE_INTERVAL_MS))return null;
        inFlight=true;lastProbe=elapsed;
        return new Probe(source,generation);
    }
    public synchronized String label(){return label;}
    public synchronized boolean complete(Probe probe,String value) {
        if(probe.source!=source||probe.generation!=generation)return false;
        inFlight=false;label=value;
        return true;
    }
}
