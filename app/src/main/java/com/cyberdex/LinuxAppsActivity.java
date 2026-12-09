package com.cyberdex;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import java.io.*;

/** Small Debian package catalog backed by apt inside the app's PRoot rootfs. */
public final class LinuxAppsActivity extends Activity {
    private LinuxRuntime runtime; private TextView output; private LinearLayout root; private Process process; private BufferedWriter stdin;
    @Override public void onCreate(Bundle b){super.onCreate(b);runtime=new LinuxRuntime(this);getWindow().setStatusBarColor(Color.rgb(7,10,16));getWindow().setNavigationBarColor(Color.rgb(7,10,16));
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(16,14,16,14);root.setBackgroundColor(Color.rgb(7,10,16));
        TextView h=new TextView(this);h.setText("cyberDEX  /  LINUX APP CATALOG");h.setTextColor(Color.rgb(72,220,255));h.setTextSize(18);root.addView(h);
        TextView note=new TextView(this);note.setText("Packages install into the Debian ARM64 environment. Internet and free storage are required.");note.setTextColor(Color.LTGRAY);note.setTextSize(12);root.addView(note);
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        output=new TextView(this);output.setTextColor(Color.WHITE);output.setTextSize(11);output.setText("Ready. Install a package below.");root.addView(output,new LinearLayout.LayoutParams(-1,120));
        add(list,"UPDATE PACKAGE LIST","apt update");
        add(list,"ESSENTIAL TOOLS • htop, git, nano, Python","apt install -y htop git nano python3 python3-pip");
        add(list,"WEB BROWSER • Chromium","apt install -y chromium");
        add(list,"LIGHT DESKTOP • XFCE + VNC SERVER","apt install -y xfce4 xfce4-terminal dbus-x11 tigervnc-standalone-server");
        add(list,"DEVELOPER TOOLS • compiler, make, cmake","apt install -y build-essential cmake nodejs npm");
        add(list,"INSTALL VS CODE WEB IDE","npm install -g code-server");
        add(list,"START VS CODE WEB IDE • localhost:8080","nohup code-server --bind-addr 127.0.0.1:8080 --auth none >/tmp/cdx-code-server.log 2>&1 &");
        add(list,"CONFIGURE XFCE STARTUP","mkdir -p ~/.vnc && echo startxfce4 > ~/.vnc/xstartup && chmod +x ~/.vnc/xstartup");
        add(list,"START XFCE DESKTOP • VNC localhost:5901","vncserver :1 -localhost yes -SecurityTypes None -geometry 1280x720 -depth 16");
        add(list,"STOP XFCE DESKTOP","vncserver -kill :1");
        add(list,"INSTALL IN-APP LINUX DESKTOP VIEWER","apt install -y novnc websockify");
        add(list,"START IN-APP DESKTOP VIEWER • localhost:6080","nohup websockify --web=/usr/share/novnc 127.0.0.1:6080 127.0.0.1:5901 >/tmp/cdx-websockify.log 2>&1 &");
        add(list,"OPEN CHROMIUM INSIDE LINUX DESKTOP","nohup chromium --no-sandbox --disable-dev-shm-usage >/tmp/cdx-chromium.log 2>&1 &");
        add(list,"ARCHIVE TOOLS","apt install -y unzip zip p7zip-full");
        Button ide=new Button(this);ide.setText("OPEN VS CODE WEB IDE IN CYBERDEX");root.addView(ide);ide.setOnClickListener(v->startActivity(new android.content.Intent(this,LinuxWebActivity.class)));
        Button desktop=new Button(this);desktop.setText("OPEN XFCE DESKTOP INSIDE CYBERDEX");root.addView(desktop);desktop.setOnClickListener(v->{android.content.Intent i=new android.content.Intent(this,LinuxWebActivity.class);i.putExtra("url","http://127.0.0.1:6080/vnc.html?host=127.0.0.1&port=6080&autoconnect=true&resize=scale");i.putExtra("mode","vnc");startActivity(i);});
        Button discord=new Button(this);discord.setText("OPEN DISCORD WEB IN CYBERDEX");root.addView(discord);discord.setOnClickListener(v->{android.content.Intent i=new android.content.Intent(this,LinuxWebActivity.class);i.putExtra("url","https://discord.com/app");startActivity(i);});
        Button terminal=new Button(this);terminal.setText("OPEN LINUX TERMINAL");root.addView(terminal);terminal.setOnClickListener(v->startActivity(new android.content.Intent(this,LinuxTerminalActivity.class)));
        setContentView(root);
    }
    private void add(LinearLayout list,String title,String cmd){Button b=new Button(this);b.setText(title);b.setAllCaps(false);list.addView(b);b.setOnClickListener(v->run(cmd));}
    private void run(String cmd){if(!runtime.isInstalled()){output.setText("Install Debian first from the Linux page.");return;}try{if(stdin==null){process=runtime.startShell();stdin=new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));new Thread(()->{try(BufferedReader r=new BufferedReader(new InputStreamReader(process.getInputStream()))){String line;while((line=r.readLine())!=null){String x=line;runOnUiThread(()->output.append("\\n"+x));}}catch(Exception ignored){}},"cdx-app-catalog-output").start();}stdin.write(cmd);stdin.newLine();stdin.flush();output.setText("Running: "+cmd);}catch(Exception e){output.setText("Could not run command: "+e.getMessage());}}
    @Override protected void onDestroy(){if(process!=null)process.destroy();super.onDestroy();}
}
