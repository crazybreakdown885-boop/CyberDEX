package com.cyberdex;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.*;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.Surface;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import javax.crypto.SecretKey;

public class SenderService extends Service {
    public static final String EXTRA_RESULT_CODE="result_code",EXTRA_DATA="projection_data",EXTRA_HOST="receiver_host",EXTRA_PIN="pairing_pin",EXTRA_BITRATE="video_bitrate",EXTRA_MAX_WIDTH="max_width",EXTRA_FPS="video_fps";
    private static final int MAGIC=0x43584458,PING_MAGIC=0x50494E47,PONG_MAGIC=0x504F4E47,NOTIFICATION=7;
    private volatile boolean running=false;
    private volatile Socket socket;
    private volatile MediaCodec encoder;
    private volatile MediaProjection projection;
    private volatile VirtualDisplay display;
    private PowerManager.WakeLock wakeLock;
    private Thread worker,heartbeat;
    private final Object outputLock=new Object();
    private volatile DataOutputStream output;
    private volatile DataInputStream input;

    @Override public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("cyberdex_stream","cyberDEX transmission",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(running)return START_NOT_STICKY;
        Notification note=notification("Connecting to receiver…");
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(NOTIFICATION,note);
        try{PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);wakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"cyberDEX:ScreenStream");wakeLock.setReferenceCounted(false);wakeLock.acquire(6L*60L*60L*1000L);}catch(Exception ignored){}
        int result=intent==null?0:intent.getIntExtra(EXTRA_RESULT_CODE,0);
        Intent data=intent==null?null:(Build.VERSION.SDK_INT>=33?intent.getParcelableExtra(EXTRA_DATA,Intent.class):intent.getParcelableExtra(EXTRA_DATA));
        String host=intent==null?"":intent.getStringExtra(EXTRA_HOST),pin=intent==null?"":intent.getStringExtra(EXTRA_PIN);
        int bitrate=intent==null?900000:intent.getIntExtra(EXTRA_BITRATE,900000),width=intent==null?854:intent.getIntExtra(EXTRA_MAX_WIDTH,854),fps=intent==null?30:intent.getIntExtra(EXTRA_FPS,30);
        if(data==null||host==null||host.trim().isEmpty()||pin==null||!pin.matches("[0-9]{6}")){stopSelf(startId);return START_NOT_STICKY;}
        running=true;worker=new Thread(()->runStream(result,data,host.trim(),pin,bitrate,width,fps,startId),"cyberdex-capture");worker.start();return START_NOT_STICKY;
    }
    private Notification notification(String message){Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"cyberdex_stream"):new Notification.Builder(this);return b.setContentTitle("cyberDEX").setContentText(message).setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).build();}
    private void status(String s){try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION,notification(s));}catch(Exception ignored){}}
    private void runStream(int result,Intent grant,String host,String pin,int bitrate,int maxWidth,int fps,int startId){
        DataOutputStream out=null;DataInputStream in=null;long counter=0;byte[] nonce=new byte[4];new SecureRandom().nextBytes(nonce);
        try{
            status("Connecting to "+host+":5000");
            Socket s=new Socket();socket=s;s.setTcpNoDelay(true);s.setKeepAlive(true);s.connect(new InetSocketAddress(host,5000),6000);s.setSoTimeout(15000);
            out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));in=new DataInputStream(new BufferedInputStream(s.getInputStream()));output=out;input=in;
            out.writeInt(MAGIC);out.flush();byte[] salt=new byte[16];in.readFully(salt);SecretKey key=StreamCrypto.deriveKey(pin,salt);
            out.write(StreamCrypto.proof(key));out.flush();if(in.readInt()!=1)throw new SecurityException("Incorrect pairing PIN");
            out.write(nonce);out.flush();s.setSoTimeout(0);
            startHeartbeat(in,out);
            MediaProjectionManager pm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection=pm.getMediaProjection(result,grant);if(projection==null)throw new IllegalStateException("Screen capture permission expired");
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){running=false;closeSocket();}},new Handler(Looper.getMainLooper()));
            DisplayMetrics dm=new DisplayMetrics();((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
            int w=dm.widthPixels,h=dm.heightPixels;if(w<2||h<2)throw new IllegalStateException("Invalid display dimensions");
            float scale=Math.min(1f,(float)maxWidth/w);w=Math.max(2,((int)(w*scale))&~1);h=Math.max(2,((int)(h*scale))&~1);
            MediaFormat fmt=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,w,h);
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            fmt.setInteger(MediaFormat.KEY_BIT_RATE,bitrate);fmt.setInteger(MediaFormat.KEY_FRAME_RATE,fps);fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);encoder.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
            Surface inputSurface=encoder.createInputSurface();encoder.start();
            display=projection.createVirtualDisplay("cyberDEX",w,h,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,inputSurface,null,null);
            if(display==null)throw new IllegalStateException("Virtual display creation failed");
            MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();boolean headerSent=false;
            ByteArrayOutputStream frameBytes=new ByteArrayOutputStream();long pts=0;int frameFlags=0;
            status("LIVE • "+w+"x"+h+" • "+fps+" FPS");
            while(running){
                int ix=encoder.dequeueOutputBuffer(bi,10000);
                if(ix==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat f=encoder.getOutputFormat();ByteBuffer b0=f.getByteBuffer("csd-0"),b1=f.getByteBuffer("csd-1");
                    if(b0==null)throw new IOException("Encoder did not provide H.264 SPS");
                    byte[] a=copy(b0),b=b1==null?new byte[0]:copy(b1);
                    ByteArrayOutputStream hb=new ByteArrayOutputStream();DataOutputStream hd=new DataOutputStream(hb);
                    hd.writeInt(w);hd.writeInt(h);hd.writeInt(a.length);hd.write(a);hd.writeInt(b.length);if(b.length>0)hd.write(b);
                    writeEncrypted(out,key,nonce,counter++,hb.toByteArray());headerSent=true;
                }else if(ix>=0){
                    try{
                        ByteBuffer buf=encoder.getOutputBuffer(ix);
                        if(buf!=null&&bi.size>0&&headerSent&&(bi.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                            byte[] bytes=new byte[bi.size];buf.position(bi.offset);buf.limit(bi.offset+bi.size);buf.get(bytes);
                            if(frameBytes.size()==0){pts=bi.presentationTimeUs;frameFlags=bi.flags;}else frameFlags|=bi.flags;
                            frameBytes.write(bytes);
                            if((bi.flags&MediaCodec.BUFFER_FLAG_PARTIAL_FRAME)==0){
                                ByteArrayOutputStream pb=new ByteArrayOutputStream();DataOutputStream pd=new DataOutputStream(pb);
                                pd.writeLong(pts);pd.writeInt(frameFlags);byte[] full=frameBytes.toByteArray();pd.writeInt(full.length);pd.write(full);
                                writeEncrypted(out,key,nonce,counter++,pb.toByteArray());frameBytes.reset();frameFlags=0;
                            }
                        }
                    }finally{encoder.releaseOutputBuffer(ix,false);}
                }
            }
        }catch(Exception e){if(running)status("STOPPED • "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage()));}
        finally{
            running=false;closeSocket();
            try{if(display!=null)display.release();}catch(Exception ignored){}display=null;
            try{if(encoder!=null)encoder.stop();}catch(Exception ignored){}try{if(encoder!=null)encoder.release();}catch(Exception ignored){}encoder=null;
            try{if(projection!=null)projection.stop();}catch(Exception ignored){}projection=null;
            try{if(wakeLock!=null&&wakeLock.isHeld())wakeLock.release();}catch(Exception ignored){}wakeLock=null;
            stopForeground(true);stopSelf(startId);
        }
    }
    private byte[] copy(ByteBuffer source){ByteBuffer b=source.duplicate();byte[] a=new byte[b.remaining()];b.get(a);return a;}
    private void writeEncrypted(DataOutputStream out,SecretKey key,byte[] nonce,long seq,byte[] clear)throws Exception{
        byte[] encrypted=StreamCrypto.encrypt(key,nonce,seq,clear);
        synchronized(outputLock){out.writeInt(encrypted.length);out.writeLong(seq);out.write(encrypted);out.flush();}
    }
    private void startHeartbeat(DataInputStream in,DataOutputStream out){
        heartbeat=new Thread(()->{try{while(running){int magic=in.readInt();if(magic!=PING_MAGIC)throw new IOException("Invalid heartbeat");long stamp=in.readLong();synchronized(outputLock){out.writeInt(PONG_MAGIC);out.writeLong(stamp);out.flush();}}}catch(Exception e){if(running){status("Connection lost");running=false;closeSocket();}}},"cyberdex-heartbeat");heartbeat.setDaemon(true);heartbeat.start();
    }
    private void closeSocket(){try{Socket s=socket;if(s!=null)s.close();}catch(Exception ignored){}}
    @Override public void onDestroy(){running=false;closeSocket();super.onDestroy();}
    @Override public android.os.IBinder onBind(Intent i){return null;}
}
