package com.cyberdex;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Local-only mDNS discovery for CyberDEX peers. No IP or PIN is entered by the user. */
public final class NearbyDiscovery {
    public interface Listener {
        void onPeers(List<Peer> peers);
        void onError(String message);
    }
    public static final class Peer {
        public final String name, host;
        public final int port;
        Peer(String n,String h,int p){name=n;host=h;port=p;}
        @Override public String toString(){return name+"  •  "+host+":"+port;}
    }
    private final NsdManager nsd;
    private final Listener listener;
    private final List<Peer> peers=Collections.synchronizedList(new ArrayList<>());
    private NsdManager.DiscoveryListener discovery;
    public NearbyDiscovery(Context context,Listener listener){this.nsd=(NsdManager)context.getSystemService(Context.NSD_SERVICE);this.listener=listener;}
    public void start(){
        if(discovery!=null)return;
        discovery=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String type){}
            public void onServiceFound(NsdServiceInfo info){
                if(!"_cyberdex._tcp.".equals(info.getServiceType()))return;
                nsd.resolveService(info,new NsdManager.ResolveListener(){
                    public void onResolveFailed(NsdServiceInfo s,int e){listener.onError("Não foi possível identificar "+s.getServiceName());}
                    public void onServiceResolved(NsdServiceInfo s){
                        String host=s.getHost()==null?"":s.getHost().getHostAddress();
                        Peer p=new Peer(s.getServiceName(),host,s.getPort());
                        synchronized(peers){for(Peer old:peers)if(old.name.equals(p.name)&&old.host.equals(p.host))return;peers.add(p);}
                        listener.onPeers(snapshot());
                    }
                });
            }
            public void onServiceLost(NsdServiceInfo info){synchronized(peers){for(int i=peers.size()-1;i>=0;i--){if(peers.get(i).name.equals(info.getServiceName()))peers.remove(i);}}listener.onPeers(snapshot());}
            public void onDiscoveryStopped(String type){}
            public void onStartDiscoveryFailed(String type,int e){stop();listener.onError("Falha ao iniciar descoberta local ("+e+")");}
            public void onStopDiscoveryFailed(String type,int e){stop();listener.onError("Falha ao encerrar descoberta ("+e+")");}
        };
        nsd.discoverServices("_cyberdex._tcp.",NsdManager.PROTOCOL_DNS_SD,discovery);
    }
    private List<Peer> snapshot(){synchronized(peers){return new ArrayList<>(peers);}}
    public void stop(){if(discovery!=null){try{nsd.stopServiceDiscovery(discovery);}catch(Exception ignored){}discovery=null;}}
}
