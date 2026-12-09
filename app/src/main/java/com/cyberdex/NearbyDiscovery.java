package com.cyberdex;

import android.content.Context;
import android.net.wifi.WifiManager;
import java.net.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** Broadcast-based LAN discovery compatible with the built-in receiver. */
public final class NearbyDiscovery {
    public interface Listener { void onPeers(List<Peer> peers); void onError(String message); }
    public static final class Peer {
        public final String name, host, pin;
        public final int port;
        Peer(String n,String h,String p,int pt){name=n;host=h;pin=p;port=pt;}
        @Override public String toString(){return name+" • "+host;}
    }
    private final Context context;
    private final Listener listener;
    private final List<Peer> peers=new CopyOnWriteArrayList<>();
    private volatile boolean running;
    private volatile long generation;
    private Thread worker;
    public NearbyDiscovery(Context c,Listener l){context=c.getApplicationContext();listener=l;}
    public synchronized void start(){
        if(running)return;running=true;final long token=++generation;
        worker=new Thread(()->scan(token),"cyberdex-lan-discovery");worker.setDaemon(true);worker.start();
    }
    private void scan(long token){
        WifiManager wm=(WifiManager)context.getSystemService(Context.WIFI_SERVICE);
        WifiManager.MulticastLock lock=null;
        try{
            if(wm!=null){lock=wm.createMulticastLock("cyberDEX-discovery");lock.setReferenceCounted(false);lock.acquire();}
            try(DatagramSocket socket=new DatagramSocket()){
                socket.setBroadcast(true);socket.setSoTimeout(650);
                byte[] request="CYBERDEX_DISCOVER_V1".getBytes("UTF-8");
                long end=System.currentTimeMillis()+4500;
                while(running&&token==generation&&System.currentTimeMillis()<end){
                    try{socket.send(new DatagramPacket(request,request.length,InetAddress.getByName("255.255.255.255"),5001));}catch(Exception ignored){}
                    long until=System.currentTimeMillis()+650;
                    while(running&&token==generation&&System.currentTimeMillis()<until){
                        try{
                            byte[] data=new byte[256];DatagramPacket p=new DatagramPacket(data,data.length);socket.receive(p);
                            String reply=new String(p.getData(),0,p.getLength(),"UTF-8");
                            String[] parts=reply.split("\\|");
                            if(parts.length==3&&"CYBERDEX_HERE_V1".equals(parts[0])&&parts[1].matches("[0-9]{6}")){
                                int port=Integer.parseInt(parts[2]);Peer peer=new Peer("cyberDEX receiver",p.getAddress().getHostAddress(),parts[1],port);
                                boolean exists=false;for(Peer old:peers)if(old.host.equals(peer.host)){exists=true;break;}
                                if(!exists){peers.add(peer);listener.onPeers(new ArrayList<>(peers));}
                            }
                        }catch(SocketTimeoutException ignored){}
                    }
                }
            }
        }catch(Exception e){if(running)listener.onError("Descoberta Wi-Fi indisponível: "+e.getMessage());}
        finally{if(lock!=null&&lock.isHeld())try{lock.release();}catch(Exception ignored){}}
        if(running&&token==generation)listener.onPeers(new ArrayList<>(peers));
    }
    public synchronized void stop(){running=false;generation++;if(worker!=null){worker.interrupt();worker=null;}}
}
