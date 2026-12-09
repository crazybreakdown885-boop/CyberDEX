package com.cyberdex;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import java.io.*;

/** Lightweight always-on-top RAM/CPU monitor. */
public final class PerformanceOverlayService extends Service {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private WindowManager wm; private TextView badge; private long previousTotal,previousIdle;
    private final Runnable tick=new Runnable(){public void run(){if(badge==null)return;ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);double total=mi.totalMem/1073741824.0,free=mi.availMem/1073741824.0;double cpu=readCpu();badge.setText(String.format(java.util.Locale.US,"cyberDEX  CPU %.0f%%\nRAM %.1f / %.1f GB",cpu,(total-free),total));handler.postDelayed(this,1000);}};
    @Override public void onCreate(){super.onCreate();Notification note;if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("cdx_overlay","cyberDEX performance overlay",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);note=new Notification.Builder(this,"cdx_overlay").setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("cyberDEX monitor").setContentText("CPU and RAM overlay active").build();}else{note=new Notification.Builder(this).setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("cyberDEX monitor").setContentText("CPU and RAM overlay active").build();}startForeground(19,note);
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);badge=new TextView(this);badge.setTextColor(Color.rgb(90,235,255));badge.setTextSize(11);badge.setPadding(12,8,12,8);badge.setBackgroundColor(0xCC08121D);badge.setOnTouchListener(new View.OnTouchListener(){float x,y;int ox,oy;public boolean onTouch(View v,android.view.MotionEvent e){WindowManager.LayoutParams p=(WindowManager.LayoutParams)v.getLayoutParams();if(e.getAction()==0){x=e.getRawX();y=e.getRawY();ox=p.x;oy=p.y;return true;}if(e.getAction()==2){p.x=ox+(int)(e.getRawX()-x);p.y=oy+(int)(e.getRawY()-y);wm.updateViewLayout(v,p);return true;}return true;}});
        int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;WindowManager.LayoutParams lp=new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.END;lp.x=18;lp.y=120;try{wm.addView(badge,lp);handler.post(tick);}catch(Exception e){stopSelf();}
    }
    private double readCpu(){try{BufferedReader r=new BufferedReader(new FileReader("/proc/stat"));String[] a=r.readLine().trim().split("\\s+");r.close();long idle=Long.parseLong(a[4]),total=0;for(int i=1;i<a.length;i++)total+=Long.parseLong(a[i]);long dt=total-previousTotal,di=idle-previousIdle;previousTotal=total;previousIdle=idle;return dt<=0?0:100.0*(dt-di)/dt;}catch(Exception e){return 0;}}
    @Override public int onStartCommand(Intent i,int f,int id){return START_STICKY;}
    @Override public void onDestroy(){handler.removeCallbacks(tick);if(badge!=null&&wm!=null)try{wm.removeView(badge);}catch(Exception ignored){}stopForeground(true);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
