package com.cyberdex;

import android.app.Activity;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import android.graphics.Typeface;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import javax.crypto.SecretKey;

public class ReceiverActivity extends Activity implements SurfaceHolder.Callback {
    private static final int PORT=5000, DISCOVERY=5001, PING_MAGIC=0x50494E47, PONG_MAGIC=0x504F4E47;
    private SurfaceView video;
    private TextView info, metrics;
    private LinearLayout setup;
    private volatile boolean running=true, connected=false;
    private volatile Surface activeSurface;
    private volatile Socket client;
    private volatile ServerSocket server;
    private volatile MediaCodec decoder;
    private DatagramSocket discovery;
    private WifiManager.MulticastLock multicastLock;
    private final String pin=String.format(Locale.US,"%06d",new SecureRandom().nextInt(1000000));
    private long frames=0, lastFps=System.currentTimeMillis(), pingSent=0;
    private volatile long pingMs=-1;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.MONOSPACE);return t;}

    @Override public void onCreate(Bundle b){
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);immersive();
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        video=new SurfaceView(this);video.setBackgroundColor(Color.BLACK);root.addView(video,new FrameLayout.LayoutParams(-1,-1));video.getHolder().addCallback(this);
        metrics=text("FPS --   PING -- ms",11,Color.rgb(0,230,255));metrics.setPadding(dp(9),dp(6),dp(9),dp(6));
        metrics.setBackgroundColor(0x99030A10);FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);mp.setMargins(dp(8),dp(8),0,0);root.addView(metrics,mp);
        setup=new LinearLayout(this);setup.setOrientation(LinearLayout.VERTICAL);setup.setPadding(dp(18),dp(16),dp(18),dp(16));setup.setBackgroundColor(0xF20A1722);
        TextView title=text("cyberDEX  //  RECEIVER",21,Color.WHITE);setup.addView(title);
        setup.addView(text("PAIRING PIN",10,Color.rgb(255,178,55)));
        TextView code=text(pin,34,Color.rgb(0,225,255));setup.addView(code);
        info=text("Starting local listener…",12,Color.LTGRAY);setup.addView(info);
        Button copy=new Button(this);copy.setText("COPY RECEIVER IP");copy.setAllCaps(false);copy.setOnClickListener(v->copyAddresses());setup.addView(copy);
        Button close=new Button(this);close.setText("CLOSE RECEIVER");close.setAllCaps(false);close.setOnClickListener(v->finish());setup.addView(close);
        FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);sp.setMargins(dp(18),dp(18),dp(18),dp(18));root.addView(setup,sp);
        video.setOnClickListener(v->{metrics.setVisibility(metrics.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);});
        setContentView(root);
        try{WifiManager w=(WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);multicastLock=w.createMulticastLock("cyberDEX-discovery");multicastLock.setReferenceCounted(false);multicastLock.acquire();}catch(Exception ignored){}
        new Thread(this::discoveryLoop,"cdx-discovery").start();
        new Thread(this::serverLoop,"cdx-listener").start();
    }
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894|1024|512|4096);}
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}
    @Override public void surfaceCreated(SurfaceHolder h){activeSurface=h.getSurface();}
    @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int hgt){activeSurface=h.getSurface();}
    @Override public void surfaceDestroyed(SurfaceHolder h){if(activeSurface==h.getSurface())activeSurface=null;try{if(client!=null)client.close();}catch(Exception ignored){}}

    private void discoveryLoop(){
        try{
            DatagramSocket d=new DatagramSocket(null);discovery=d;d.setReuseAddress(true);d.setBroadcast(true);d.bind(new InetSocketAddress(DISCOVERY));d.setSoTimeout(1000);
            byte[] buf=new byte[128];
            while(running){try{DatagramPacket p=new DatagramPacket(buf,buf.length);d.receive(p);
                String q=new String(p.getData(),0,p.getLength(),"UTF-8");
                if("CYBERDEX_DISCOVER_V1".equals(q)){byte[] a=("CYBERDEX_HERE_V1|"+pin+"|"+PORT).getBytes("UTF-8");d.send(new DatagramPacket(a,a.length,p.getAddress(),p.getPort()));}
            }catch(SocketTimeoutException ignored){}}
        }catch(Exception e){showInfo("Discovery unavailable: "+e.getMessage());}
    }
    private void serverLoop(){
        try{
            ServerSocket s=new ServerSocket();server=s;s.setReuseAddress(true);s.bind(new InetSocketAddress(PORT));s.setSoTimeout(1000);
            showInfo("READY • PIN "+pin+"\nListening on local Wi-Fi / USB RNDIS");
            while(running){try{Socket c=s.accept();client=c;c.setTcpNoDelay(true);c.setKeepAlive(true);c.setSoTimeout(0);
                try{while(running&&(activeSurface==null||!activeSurface.isValid()))Thread.sleep(80);if(!running)break;receive(c,activeSurface);}
                catch(Exception e){showInfo("LINK LOST • "+e.getMessage()+"\nWaiting for reconnect");}
                finally{try{c.close();}catch(Exception ignored){}client=null;releaseDecoder();connected=false;}
                if(running)showInfo("READY • PIN "+pin+"\nWaiting for transmitter");
            }catch(SocketTimeoutException ignored){}}
        }catch(Exception e){if(running)showInfo("Listener error: "+e.getMessage());}
    }
    private void receive(Socket socket,Surface surface)throws Exception{
        DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        if(in.readInt()!=0x43584458)throw new IOException("Incompatible protocol");
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);out.write(salt);out.flush();
        SecretKey key=StreamCrypto.deriveKey(pin,salt);byte[] proof=new byte[32];in.readFully(proof);
        boolean ok=StreamCrypto.proofMatches(key,proof);out.writeInt(ok?1:0);out.flush();if(!ok)throw new SecurityException("Wrong pairing PIN");
        byte[] nonce=new byte[4];in.readFully(nonce);long counter=0;
        byte[] header=readEncrypted(in,key,nonce,counter++);
        DataInputStream h=new DataInputStream(new ByteArrayInputStream(header));
        int width=h.readInt(),height=h.readInt();if(width<2||height<2||width>4096||height>4096)throw new IOException("Invalid dimensions");
        int n0=h.readInt();if(n0<1||n0>65536)throw new IOException("Missing H264 SPS");byte[] csd0=new byte[n0];h.readFully(csd0);
        int n1=h.readInt();if(n1<0||n1>65536)throw new IOException("Invalid H264 PPS");byte[] csd1=n1==0?null:new byte[n1];if(csd1!=null)h.readFully(csd1);
        Surface decodeSurface=fitVideo(width,height);
        MediaFormat fmt=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,width,height);
        fmt.setByteBuffer("csd-0",ByteBuffer.wrap(csd0));if(csd1!=null)fmt.setByteBuffer("csd-1",ByteBuffer.wrap(csd1));
        MediaCodec codec=MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);decoder=codec;codec.configure(fmt,decodeSurface,null,0);codec.start();
        connected=true;showConnected();
        long lastPing=0;frames=0;lastFps=System.currentTimeMillis();
        MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();
        while(running&&!socket.isClosed()){
            if(System.currentTimeMillis()-lastPing>1000){synchronized(out){pingSent=System.nanoTime();out.writeInt(PING_MAGIC);out.writeLong(pingSent);out.flush();}lastPing=System.currentTimeMillis();}
            int size=in.readInt();
            if(size==PONG_MAGIC){long sent=in.readLong();pingMs=Math.max(0,(System.nanoTime()-sent)/1000000L);updateMetrics();continue;}
            if(size<16||size>8_100_000)throw new IOException("Invalid packet length "+size);
            long seq=in.readLong();if(seq!=counter++)throw new SecurityException("Encrypted sequence mismatch");
            byte[] encrypted=new byte[size];in.readFully(encrypted);byte[] packet=StreamCrypto.decrypt(key,nonce,seq,encrypted);
            DataInputStream f=new DataInputStream(new ByteArrayInputStream(packet));long pts=f.readLong();f.readInt();int len=f.readInt();
            if(len<1||len>8_000_000)throw new IOException("Invalid frame size");byte[] frame=new byte[len];f.readFully(frame);
            int ix=codec.dequeueInputBuffer(10000);while(ix<0&&running)ix=codec.dequeueInputBuffer(10000);
            if(ix>=0){ByteBuffer ib=codec.getInputBuffer(ix);if(ib==null||len>ib.capacity())throw new IOException("Decoder input too small");ib.clear();ib.put(frame);codec.queueInputBuffer(ix,0,len,pts,0);}
            int oi=codec.dequeueOutputBuffer(bi,0);while(oi>=0){codec.releaseOutputBuffer(oi,true);frames++;long now=System.currentTimeMillis();if(now-lastFps>=1000){updateMetrics();frames=0;lastFps=now;}oi=codec.dequeueOutputBuffer(bi,0);}
        }
    }
    private byte[] readEncrypted(DataInputStream in,SecretKey key,byte[] nonce,long expected)throws Exception{
        int n=in.readInt();if(n<16||n>100000)throw new IOException("Invalid header packet");long seq=in.readLong();if(seq!=expected)throw new SecurityException("Invalid header sequence");
        byte[] e=new byte[n];in.readFully(e);return StreamCrypto.decrypt(key,nonce,seq,e);
    }
    private Surface fitVideo(int w,int h)throws Exception{
        CountDownLatch applied=new CountDownLatch(1);
        runOnUiThread(()->{int sw=getResources().getDisplayMetrics().widthPixels,sh=getResources().getDisplayMetrics().heightPixels;
            float scale=Math.min((float)sw/w,(float)sh/h);int fw=Math.max(1,Math.round(w*scale)),fh=Math.max(1,Math.round(h*scale));
            video.setLayoutParams(new FrameLayout.LayoutParams(fw,fh,Gravity.CENTER));video.requestLayout();applied.countDown();});
        applied.await(2,java.util.concurrent.TimeUnit.SECONDS);
        long end=System.currentTimeMillis()+2500;
        while(running&&System.currentTimeMillis()<end){Surface s=activeSurface;if(s!=null&&s.isValid())return s;Thread.sleep(40);}
        throw new IOException("Video surface did not become ready after aspect-ratio layout");
    }
    private void showConnected(){runOnUiThread(()->{setup.setVisibility(View.GONE);metrics.setVisibility(View.VISIBLE);});}
    private void updateMetrics(){final long rtt=pingMs;final long rate=frames;runOnUiThread(()->metrics.setText(String.format(Locale.US,"FPS %02d   PING %s ms",rate,rtt<0?"--":Long.toString(rtt))));}
    private void showInfo(String s){runOnUiThread(()->{if(info!=null){info.setText(s);setup.setVisibility(View.VISIBLE);}});}
    private void copyAddresses(){
        StringBuilder b=new StringBuilder();try{Enumeration<NetworkInterface> ns=NetworkInterface.getNetworkInterfaces();while(ns.hasMoreElements()){NetworkInterface n=ns.nextElement();if(!n.isUp()||n.isLoopback())continue;Enumeration<InetAddress> as=n.getInetAddresses();while(as.hasMoreElements()){InetAddress a=as.nextElement();if(a instanceof Inet4Address&&!a.isLoopbackAddress()){if(b.length()>0)b.append("\n");b.append(n.getName()).append(": ").append(a.getHostAddress());}}}}catch(Exception ignored){}
        String value=b.toString();if(value.isEmpty())value="No network IP. Enable Wi-Fi or USB tethering/RNDIS.";
        ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("cyberDEX IP",value));
        Toast.makeText(this,"IP information copied",Toast.LENGTH_SHORT).show();
    }
    private void releaseDecoder(){try{if(decoder!=null)decoder.stop();}catch(Exception ignored){}try{if(decoder!=null)decoder.release();}catch(Exception ignored){}decoder=null;}
    @Override protected void onDestroy(){running=false;try{if(client!=null)client.close();}catch(Exception ignored){}try{if(server!=null)server.close();}catch(Exception ignored){}try{if(discovery!=null)discovery.close();}catch(Exception ignored){}try{if(multicastLock!=null&&multicastLock.isHeld())multicastLock.release();}catch(Exception ignored){}releaseDecoder();super.onDestroy();}
}
