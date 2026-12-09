package com.cyberdex;

import android.app.*;
import android.os.Vibrator;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.provider.Settings;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final int bg=Color.rgb(7,10,16), panel=Color.rgb(17,24,35), cyan=Color.rgb(72,220,255), muted=Color.rgb(148,163,184);
    private LinearLayout content, nav;
    private String page="HOME";
    private TextView inputStatus;
    private NearbyDiscovery nearby;
    private LinearLayout peerList;
    private TextView discoveryStatus;
    private NearbyDiscovery.Peer selectedPeer;
    private int streamWidth=1280,streamFps=30,streamBitrate=1800000;
    private static final int REQUEST_CAPTURE=510;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView txt(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));return t;}
    private GradientDrawable shape(int color,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));d.setStroke(dp(1),stroke);return d;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);buildShell();showPage("HOME");}
    private void buildShell(){
        LinearLayout root=vertical();root.setBackgroundColor(bg);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(20),dp(17),dp(20),dp(14));
        LinearLayout brand=vertical();TextView logo=txt("cyberDEX",25,Color.WHITE);logo.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));brand.addView(logo);brand.addView(txt("PLAY • DISCOVER • CONNECT",9,cyan));header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView status=txt("● SYSTEM ONLINE",10,cyan);header.addView(status);root.addView(header);
        ScrollView scroll=new ScrollView(this);content=vertical();content.setPadding(dp(18),dp(10),dp(18),dp(20));scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        HorizontalScrollView hsv=new HorizontalScrollView(this);hsv.setHorizontalScrollBarEnabled(false);nav=new LinearLayout(this);nav.setPadding(dp(8),dp(8),dp(8),dp(10));nav.setBackgroundColor(Color.rgb(12,17,26));hsv.addView(nav);root.addView(hsv);
        setContentView(root);String[] tabs={"HOME","APPS","STREAM","LINUX","CONTROLS","FILES","SETTINGS"};
        for(String tab:tabs){TextView b=txt(tab,10,tab.equals(page)?cyan:muted);b.setPadding(dp(13),dp(12),dp(13),dp(12));b.setOnClickListener(v->showPage(tab));nav.addView(b);}
    }
    private void showPage(String p){page=p;nav.removeAllViews();String[] tabs={"HOME","APPS","STREAM","LINUX","CONTROLS","FILES","SETTINGS"};for(String tab:tabs){TextView b=txt((tab.equals(p)?"◆ ":"")+tab,10,tab.equals(p)?cyan:muted);b.setPadding(dp(13),dp(12),dp(13),dp(12));b.setOnClickListener(v->showPage(tab));nav.addView(b);}content.removeAllViews();
        switch(p){case "HOME":home();break;case "APPS":listLaunchables(false);break;case "STREAM":streamPage();break;case "LINUX":linuxPage();break;case "CONTROLS":controlsPage();break;case "FILES":filesPage();break;default:settingsPage();}
    }
    private void title(String eyebrow,String heading,String desc){content.addView(txt(eyebrow,10,cyan));gap(content,5);TextView h=txt(heading,27,Color.WHITE);h.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));content.addView(h);gap(content,4);content.addView(txt(desc,12,muted));gap(content,18);}
    private LinearLayout card(){LinearLayout c=vertical();c.setPadding(dp(16),dp(15),dp(16),dp(15));c.setBackground(shape(panel,Color.rgb(37,51,69)));content.addView(c);return c;}
    private void home(){title("YOUR GAMING SPACE","Good evening.","Your library, Linux workspace and connected devices."); android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo(); ((android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi); LinearLayout stats=card(); stats.setOrientation(LinearLayout.HORIZONTAL); stats.addView(txt(String.format(java.util.Locale.US,"%.1f GB RAM FREE",mi.availMem/1073741824.0),12,cyan),new LinearLayout.LayoutParams(0,-2,1)); stats.addView(txt(mi.lowMemory?"LOW MEMORY":"MEMORY OK",10,muted)); gap(content,10);
        LinearLayout hero=card();hero.addView(txt("GAMING HUB",10,cyan));gap(hero,7);hero.addView(txt("Your games. One place.",21,Color.WHITE));gap(hero,4);hero.addView(txt("Installed games appear here and can be launched directly.",12,muted));gap(hero,12);Button games=button("VIEW GAME LIBRARY");hero.addView(games);games.setOnClickListener(v->showPage("APPS"));gap(content,14);
        content.addView(txt("QUICK ACCESS",12,Color.WHITE));gap(content,9);
        quick("🐧","DEBIAN LINUX","On-demand desktop environment","LINUX");gap(content,8);
        quick("▣","SCREEN SHARE","Find nearby devices on your Wi-Fi","STREAM");gap(content,8);
        quick("⌘","CONTROLLER LAB","Input devices and calibration tools","CONTROLS");gap(content,8);
        quick("▤","NETWORK STORAGE","Browse shared files on your network","FILES");gap(content,16);
        content.addView(txt("RECENTLY USED GAMES",12,Color.WHITE));gap(content,8);listAppsInto(content,true);
    }
    private void quick(String icon,String name,String desc,String target){LinearLayout c=card();c.setOrientation(LinearLayout.HORIZONTAL);TextView i=txt(icon,23,cyan);c.addView(i,new LinearLayout.LayoutParams(dp(42),-2));LinearLayout labels=vertical();labels.addView(txt(name,13,Color.WHITE));labels.addView(txt(desc,10,muted));c.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=txt("›",25,cyan);c.addView(arrow);c.setOnClickListener(v->showPage(target));}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.BLACK);b.setTextSize(12);b.setBackground(shape(cyan,cyan));return b;}
    private List<ResolveInfo> launchables(){Intent i=new Intent(Intent.ACTION_MAIN);i.addCategory(Intent.CATEGORY_LAUNCHER);return getPackageManager().queryIntentActivities(i,0);}
    private void listLaunchables(boolean onlyGames){listAppsInto(content,onlyGames);}
    private void listAppsInto(LinearLayout target,boolean onlyGames){
        ArrayList<ResolveInfo> list=new ArrayList<>(launchables());Collections.sort(list,(a,b)->String.valueOf(a.loadLabel(getPackageManager())).compareToIgnoreCase(String.valueOf(b.loadLabel(getPackageManager()))));int shown=0;
        for(ResolveInfo r:list){ActivityInfo ai=r.activityInfo;boolean game=ai.applicationInfo.category==ApplicationInfo.CATEGORY_GAME;if(onlyGames&&!game)continue;
            LinearLayout row=vertical();row.setPadding(dp(12),dp(10),dp(12),dp(10));row.setBackground(shape(panel,Color.rgb(35,47,62)));row.setOrientation(LinearLayout.HORIZONTAL);
            ImageView icon=new ImageView(this);icon.setImageDrawable(r.loadIcon(getPackageManager()));row.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));
            LinearLayout labels=vertical();labels.setPadding(dp(12),0,0,0);labels.addView(txt(String.valueOf(r.loadLabel(getPackageManager())),13,Color.WHITE));labels.addView(txt(ai.packageName,9,muted));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            row.setOnClickListener(v->{Intent launch=getPackageManager().getLaunchIntentForPackage(ai.packageName);if(launch!=null)try{startActivity(launch);}catch(Exception e){Toast.makeText(this,"Could not launch app",Toast.LENGTH_SHORT).show();}});
            target.addView(row);gap(target,6);shown++;
        }
        if(shown==0)target.addView(txt(onlyGames?"No games were identified by Android yet.":"No launchable apps found.",12,muted));
    }
    private void streamPage(){title("NEARBY DEVICES","Screen sharing","Receiver and transmitter connected over local Wi-Fi or USB network.");
        Button receiver=button("USE THIS DEVICE AS RECEIVER");content.addView(receiver);receiver.setOnClickListener(v->startActivity(new Intent(this,ReceiverActivity.class)));gap(content,10);
        LinearLayout c=card();c.addView(txt("DEVICES FOUND AUTOMATICALLY",11,cyan));gap(c,6);
        discoveryStatus=txt("Searching for CyberDEX receivers…",12,Color.WHITE);c.addView(discoveryStatus);gap(c,10);
        Button scan=button("SCAN AGAIN");c.addView(scan);gap(c,10);peerList=vertical();c.addView(peerList);
        scan.setOnClickListener(v->{selectedPeer=null;if(nearby!=null)nearby.stop();peerList.removeAllViews();discoveryStatus.setText("Searching…");startDiscovery();});
        LinearLayout q=card();q.addView(txt("STREAM QUALITY",11,cyan));gap(q,6);
        RadioGroup rg=new RadioGroup(this);String[] modes={"Low latency • 480p / 30 FPS","Balanced • 720p / 30 FPS","High quality • 1080p / 60 FPS"};
        int[] widths={854,1280,1920},fps={30,30,60},rates={850000,1800000,4500000};
        for(int i=0;i<modes.length;i++){final int ix=i;RadioButton rb=new RadioButton(this);rb.setText(modes[i]);rb.setTextColor(Color.WHITE);rg.addView(rb);if(i==1)rb.setChecked(true);rb.setOnClickListener(v->{streamWidth=widths[ix];streamFps=fps[ix];streamBitrate=rates[ix];});}
        q.addView(rg);gap(content,10);content.addView(txt("Select a device. The receiver PIN is exchanged automatically on the local network; Android asks permission before capture.",10,muted));startDiscovery();
    }
    private void startDiscovery(){if(nearby!=null)nearby.stop();nearby=new NearbyDiscovery(this,new NearbyDiscovery.Listener(){
        public void onPeers(java.util.List<NearbyDiscovery.Peer> peers){runOnUiThread(()->{if(peerList==null)return;peerList.removeAllViews();if(peers.isEmpty())peerList.addView(txt("No receiver found. Open this page on the other device and tap Use this device as receiver.",11,muted));for(NearbyDiscovery.Peer p:peers){TextView row=txt("▣  "+p.name+"\n"+p.host,13,Color.WHITE);row.setPadding(dp(12),dp(12),dp(12),dp(12));row.setBackground(shape(Color.rgb(25,37,50),cyan));row.setOnClickListener(v->{selectedPeer=p;MediaProjectionManager manager=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);startActivityForResult(manager.createScreenCaptureIntent(),REQUEST_CAPTURE);});peerList.addView(row);gap(peerList,6);}discoveryStatus.setText(peers.size()+" receiver(s) found");});}
        public void onError(String message){runOnUiThread(()->{if(discoveryStatus!=null)discoveryStatus.setText(message);});}
    });nearby.start();}
    @Override protected void onPause(){super.onPause();if(nearby!=null)nearby.stop();}
    @Override protected void onDestroy(){if(nearby!=null)nearby.stop();super.onDestroy();}
    private void linuxPage(){title("LINUX WORKSPACE","Debian ARM64","Install once. Start the Linux shell only when you need it.");
        LinuxRuntime runtime=new LinuxRuntime(this);LinearLayout c=card();c.addView(txt("DEBIAN BOOKWORM • AARCH64",11,cyan));gap(c,6);
        c.addView(txt("The root filesystem is stored privately inside CyberDEX. First installation downloads Debian and PRoot; allow several hundred MB of free space. The shell shares the Android kernel and is not a virtual machine.",12,Color.WHITE));gap(content,10);
        TextView status=txt(runtime.isInstalled()?"DEBIAN INSTALLED":"DEBIAN NOT INSTALLED",11,runtime.isInstalled()?cyan:muted);c.addView(status);
        Button install=button("INSTALL / REPAIR DEBIAN");c.addView(install);install.setOnClickListener(v->{install.setEnabled(false);status.setText("Preparing Debian…");runtime.install(new LinuxRuntime.Callback(){public void onProgress(String m){runOnUiThread(()->status.setText(m));}public void onReady(){runOnUiThread(()->{status.setText("DEBIAN READY");install.setEnabled(true);Toast.makeText(MainActivity.this,"Debian installed",Toast.LENGTH_LONG).show();});}public void onError(String m){runOnUiThread(()->{status.setText("INSTALL ERROR: "+m);install.setEnabled(true);});}});});
        gap(content,8);Button launch=button("OPEN LINUX TERMINAL");c.addView(launch);launch.setOnClickListener(v->{if(runtime.isInstalled())startActivity(new Intent(this,LinuxTerminalActivity.class));else Toast.makeText(this,"Install Debian first",Toast.LENGTH_SHORT).show();});
        gap(content,12);LinearLayout store=card();store.addView(txt("LINUX APP CATALOG",11,cyan));gap(store,6);store.addView(txt("Install Debian ARM64 packages from a visual catalog: browser, developer tools, XFCE desktop components, VNC server and utilities.",12,Color.WHITE));gap(store,8);Button catalog=button("OPEN LINUX APP CATALOG");store.addView(catalog);catalog.setOnClickListener(v->{if(runtime.isInstalled())startActivity(new Intent(this,LinuxAppsActivity.class));else Toast.makeText(this,"Install Debian first",Toast.LENGTH_SHORT).show();});
    }
    private void controlsPage(){
        title("INPUT DEVICES","Controller lab","Monitor gamepads and tune the analog dead-zone profile.");
        LinearLayout devices=card();devices.addView(txt("CONNECTED INPUT DEVICES",11,cyan));gap(devices,8);int[] ids=android.view.InputDevice.getDeviceIds();if(ids.length==0)devices.addView(txt("Connect a Bluetooth or USB gamepad to see it here.",12,muted));for(int id:ids){android.view.InputDevice d=android.view.InputDevice.getDevice(id);if(d!=null){devices.addView(txt(d.getName()+" • "+d.getSources(),12,Color.WHITE));for(android.view.InputDevice.MotionRange range:d.getMotionRanges())if((range.getSource()&android.view.InputDevice.SOURCE_JOYSTICK)==android.view.InputDevice.SOURCE_JOYSTICK)devices.addView(txt("Axis "+range.getAxis()+" • range "+range.getMin()+" to "+range.getMax(),9,muted));}}
        gap(content,10);LinearLayout t=card();t.addView(txt("LIVE INPUT MONITOR",11,cyan));gap(t,6);inputStatus=txt("Press a gamepad button or move an analog stick.",12,Color.WHITE);t.addView(inputStatus);
        gap(content,10);LinearLayout cal=card();cal.addView(txt("ANALOG DEAD-ZONE PROFILE",11,cyan));gap(cal,6);int saved=getSharedPreferences("controller",MODE_PRIVATE).getInt("deadzone",12);TextView value=txt("Dead-zone: "+saved+"%",12,Color.WHITE);cal.addView(value);SeekBar bar=new SeekBar(this);bar.setMax(40);bar.setProgress(saved);cal.addView(bar);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar v,int n,boolean user){value.setText("Dead-zone: "+n+"%");}public void onStartTrackingTouch(SeekBar v){}public void onStopTrackingTouch(SeekBar v){getSharedPreferences("controller",MODE_PRIVATE).edit().putInt("deadzone",v.getProgress()).apply();}});cal.addView(txt("Saved profile is used by CyberDEX input diagnostics. Android does not let a normal app rewrite every third-party game's raw controller input.",10,muted));
        gap(content,10);Button vib=button("TEST VIBRATION");content.addView(vib);vib.setOnClickListener(v->{Vibrator vb=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(vb!=null&&vb.hasVibrator()){if(android.os.Build.VERSION.SDK_INT>=26)vb.vibrate(android.os.VibrationEffect.createOneShot(180,100));else vb.vibrate(180);}else Toast.makeText(this,"Vibration unavailable",Toast.LENGTH_SHORT).show();});
        gap(content,8);content.addView(txt("LED colors and per-controller remapping require vendor-specific protocols. The dead-zone setting is a CyberDEX profile, not a system-wide driver patch.",10,muted));
    }
    @Override public boolean onGenericMotionEvent(android.view.MotionEvent e){if(inputStatus!=null){int dz=getSharedPreferences("controller",MODE_PRIVATE).getInt("deadzone",12);float x=e.getAxisValue(android.view.MotionEvent.AXIS_X),y=e.getAxisValue(android.view.MotionEvent.AXIS_Y);if(Math.abs(x)<dz/100f)x=0;if(Math.abs(y)<dz/100f)y=0;inputStatus.setText(String.format(java.util.Locale.US,"AXIS X=%.2f  Y=%.2f  DEAD-ZONE=%d%%  SOURCE=%d",x,y,dz,e.getSource()));}return super.onGenericMotionEvent(e);}
    @Override public boolean onKeyDown(int key,android.view.KeyEvent e){if(inputStatus!=null)inputStatus.setText("KEY DOWN: "+e.getKeyCode()+" / "+e.getDisplayLabel());return super.onKeyDown(key,e);}
    @Override public boolean onKeyUp(int key,android.view.KeyEvent e){if(inputStatus!=null)inputStatus.setText("KEY UP: "+e.getKeyCode());return super.onKeyUp(key,e);}
    private void filesPage(){title("STORAGE","File browser","Open internal, SD-card and USB folders."); LinearLayout c=card(); c.addView(txt("ANDROID STORAGE ACCESS",11,cyan)); gap(c,6); c.addView(txt("Use Android's secure folder picker to grant CyberDEX access to a folder on internal storage, SD card or USB storage.",12,Color.WHITE)); gap(content,10); Button b=button("CHOOSE STORAGE FOLDER"); content.addView(b); b.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION); startActivityForResult(i,410);}); gap(content,10); Button smb=button("CONNECT TO SMB / WINDOWS SHARE");content.addView(smb);smb.setOnClickListener(v->startActivity(new Intent(this,SmbActivity.class)));gap(content,8);Button webdav=button("CONNECT TO WEBDAV STORAGE");content.addView(webdav);webdav.setOnClickListener(v->startActivity(new Intent(this,WebDavActivity.class)));gap(content,8);content.addView(txt("SMB2/SMB3 and authenticated HTTPS WebDAV are available. Android folder picker also grants access to SD cards and USB drives.",10,muted));}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if(request==410&&result==RESULT_OK&&data!=null){getContentResolver().takePersistableUriPermission(data.getData(),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);Toast.makeText(this,"Storage folder connected",Toast.LENGTH_LONG).show();}
        if(request==411&&android.os.Build.VERSION.SDK_INT>=23&&Settings.canDrawOverlays(this)){startService(new Intent(this,PerformanceOverlayService.class));getSharedPreferences("overlay",MODE_PRIVATE).edit().putBoolean("active",true).apply();showPage("SETTINGS");}
        if(request==REQUEST_CAPTURE){if(result==RESULT_OK&&data!=null&&selectedPeer!=null){Intent service=new Intent(this,SenderService.class);service.putExtra(SenderService.EXTRA_RESULT_CODE,result);service.putExtra(SenderService.EXTRA_DATA,data);service.putExtra(SenderService.EXTRA_HOST,selectedPeer.host);service.putExtra(SenderService.EXTRA_PIN,selectedPeer.pin);service.putExtra(SenderService.EXTRA_MAX_WIDTH,streamWidth);service.putExtra(SenderService.EXTRA_FPS,streamFps);service.putExtra(SenderService.EXTRA_BITRATE,streamBitrate);if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(service);else startService(service);Toast.makeText(this,"Connecting to "+selectedPeer.name,Toast.LENGTH_LONG).show();}else Toast.makeText(this,"Screen capture cancelled",Toast.LENGTH_SHORT).show();selectedPeer=null;}
    }
    private void settingsPage(){title("PERSONALIZE","Settings","Launcher tools and performance options.");
        LinearLayout c=card();c.addView(txt("APPEARANCE",11,cyan));gap(c,7);c.addView(txt("SteamOS-inspired dark interface • adaptive layout • cyan accent",12,Color.WHITE));
        gap(content,12);LinearLayout perf=card();perf.addView(txt("PERFORMANCE OVERLAY",11,cyan));gap(perf,6);perf.addView(txt("Floating CPU and RAM monitor. Drag it anywhere on screen. Android will ask for overlay permission.",11,muted));gap(perf,8);boolean active=getSharedPreferences("overlay",MODE_PRIVATE).getBoolean("active",false);Button toggle=button(active?"STOP CPU / RAM OVERLAY":"ENABLE CPU / RAM OVERLAY");perf.addView(toggle);toggle.setOnClickListener(v->{boolean on=getSharedPreferences("overlay",MODE_PRIVATE).getBoolean("active",false);if(on){stopService(new Intent(this,PerformanceOverlayService.class));getSharedPreferences("overlay",MODE_PRIVATE).edit().putBoolean("active",false).apply();toggle.setText("ENABLE CPU / RAM OVERLAY");}else if(android.os.Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this)){startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())),411);}else{startService(new Intent(this,PerformanceOverlayService.class));getSharedPreferences("overlay",MODE_PRIVATE).edit().putBoolean("active",true).apply();toggle.setText("STOP CPU / RAM OVERLAY");}});
    }
}
