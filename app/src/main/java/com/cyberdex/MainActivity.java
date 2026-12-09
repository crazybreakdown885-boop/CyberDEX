package com.cyberdex;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final int bg=Color.rgb(7,10,16), panel=Color.rgb(17,24,35), cyan=Color.rgb(72,220,255), muted=Color.rgb(148,163,184);
    private LinearLayout content, nav;
    private String page="HOME";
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
    private void home(){title("YOUR GAMING SPACE","Good evening.","Your library, Linux workspace and connected devices.");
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
    private void streamPage(){title("NEARBY DEVICES","Screen sharing","Discover receivers on the same local Wi-Fi. No manual IP or port entry.");
        LinearLayout c=card();c.addView(txt("DISCOVERY",11,cyan));gap(c,6);c.addView(txt("Nearby device discovery and multi-quality streaming are being rebuilt as a separate low-latency service. The old TCP sender/receiver is not used by this launcher.",12,Color.WHITE));gap(c,12);c.addView(txt("Planned profiles: Low latency • Balanced • High quality",11,muted));}
    private void linuxPage(){title("DESKTOP ENVIRONMENT","Debian Linux","Start only when needed to keep Android memory available.");
        LinearLayout c=card();c.addView(txt("LINUX RUNTIME",11,cyan));gap(c,6);c.addView(txt("The integrated Debian runtime, desktop session, app store and package provisioning are not installed in this build yet. This screen is the launcher entry point; it does not pretend Linux is running.",12,Color.WHITE));}
    private void controlsPage(){title("INPUT DEVICES","Controller lab","External gamepads, keyboard and mouse.");
        LinearLayout c=card();c.addView(txt("DEVICE TEST",11,cyan));gap(c,6);c.addView(txt("Android input-device detection and live button/axis testing will be connected here. Dead-zone tuning, vibration and LED control depend on each controller exposing those features.",12,Color.WHITE));}
    private void filesPage(){title("LOCAL NETWORK","Network storage","Access shared folders from other devices over Wi-Fi.");
        LinearLayout c=card();c.addView(txt("NETWORK BROWSER",11,cyan));gap(c,6);c.addView(txt("SMB/WebDAV discovery and authenticated browsing are not connected yet. No files are uploaded or copied in the background.",12,Color.WHITE));}
    private void settingsPage(){title("PERSONALIZE","Settings","Tune the launcher experience.");
        LinearLayout c=card();c.addView(txt("APPEARANCE",11,cyan));gap(c,7);c.addView(txt("SteamOS-inspired dark interface • adaptive layout • cyan accent",12,Color.WHITE));}
}
