package com.dianbaobao.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Optional read-only driver hints. Call on a worker; no root, shell, or hidden APIs. */
final class ChargeProtocol {
    private static final ProtocolCache CACHE=new ProtocolCache();
    private static final String[] PATHS={
        "/sys/class/power_supply/usb/real_type",
        "/sys/class/power_supply/usb/usb_type",
        "/sys/class/power_supply/battery/quick_charge_type"
    };
    static String observe(Context context,int plugged,long elapsed) {
        ProtocolCache.Probe probe=CACHE.observe(plugged,elapsed);
        String label=CACHE.label();
        if(probe!=null) {
            Context app=context.getApplicationContext();
            Thread worker=new Thread(()->{
                String found=readNodes().label;
                new Handler(Looper.getMainLooper()).post(()->{
                    if(!CACHE.complete(probe,found))return;
                    // Re-read the power source before publishing an asynchronous result.
                    BatterySnapshot latest=BatterySnapshot.read(app);
                    if(latest.plugged==probe.source)BatteryWidget.updateAll(app,latest);
                });
            },"charge-protocol-probe");
            worker.setDaemon(true);worker.start();
        }
        return label;
    }
    static String read(){return readNodes().details();}

    private static Result readNodes() {
        String[] rawValues=new String[PATHS.length];
        for(int index=0;index<PATHS.length;index++) {
            try(InputStream input=new FileInputStream(PATHS[index])) {
                byte[] bytes=new byte[160];int n=input.read(bytes);
                if(n>0)rawValues[index]=new String(bytes,0,n,StandardCharsets.UTF_8).trim();
            }catch(IOException|SecurityException ignored){ }
        }
        return new Result(rawValues);
    }
    private static final class Result {
        final String[] raw;
        final String label;
        Result(String[] values){raw=values;label=preferredLabel(values);}
        String details(){
        StringBuilder result=new StringBuilder();
        for(int index=0;index<PATHS.length;index++) {
            if(raw[index]==null||raw[index].isEmpty())continue;
            String path=PATHS[index];
            result.append(path.substring(path.lastIndexOf('/')+1)).append(": ").append(raw[index]).append('\n');
            if(!path.endsWith("quick_charge_type"))result.append(L.t(R.string.protocol_prefix)).append(describe(raw[index])).append('\n');
        }
        return result.length()==0 ? L.t(R.string.protocol_unavailable) :
            result+L.t(R.string.protocol_caution);
        }
    }
    static String preferredLabel(String... values) {
        String best=null;int bestScore=0;
        for(String raw:values) {
            String candidate=label(raw);
            if(candidate==null)continue;
            int score=candidate.equals("USB PD PPS")?50:candidate.equals("USB PD")?40:
                candidate.equals("QC 3")?35:30;
            if(score>bestScore){best=candidate;bestScore=score;}
        }
        return best;
    }
    static String label(String raw) {
        String value=activeType(raw);
        if(value==null)return null;
        switch(value) {
            case "USB_PD_PPS":case "PD_PPS":case "PPS":return "USB PD PPS";
            case "USB_PD":case "PD":return "USB PD";
            case "USB_HVDCP":case "HVDCP":return "QC";
            case "USB_HVDCP_3":case "HVDCP_3":case "HVDCP3":return "QC 3";
            // Generic port types do not identify the negotiated charging protocol.
            default:return null;
        }
    }
    private static String activeType(String raw) {
        if(raw==null)return null;
        String value=raw.trim();
        int a=value.indexOf('['),b=value.indexOf(']',a+1);
        if(a>=0&&b>a&&value.indexOf('[',a+1)<0)value=value.substring(a+1,b);
        else if(a>=0||b>=0||value.matches(".*\\s+.*"))return null;
        return value.toUpperCase(Locale.ROOT);
    }
    static String describe(String raw) {
        String value=activeType(raw);
        if(value==null)return L.t(R.string.protocol_ambiguous);
        switch(value) {
            case "USB_PD_PPS":case "PD_PPS":case "PPS":return "USB PD PPS";
            case "USB_PD":case "PD":return L.t(R.string.protocol_pd);
            case "USB_HVDCP":case "HVDCP":return L.t(R.string.protocol_qc);
            case "USB_HVDCP_3":case "HVDCP_3":case "HVDCP3":return L.t(R.string.protocol_qc3);
            case "USB":case "SDP":return "USB SDP";
            case "USB_DCP":case "DCP":return L.t(R.string.protocol_dcp);
            case "USB_CDP":case "CDP":return "USB CDP";
            case "USB_TYPE_C":case "C":case "TYPE_C":return L.t(R.string.protocol_type_c);
            default:return L.t(R.string.protocol_unmapped);
        }
    }
}
