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
    private LinearLayout content, nav, categoryPanel, dock, toolbar;
    private EditText appSearch;
    private String appCategory="All";
    private boolean applicationsTab=true;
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
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.rgb(4,5,8));getWindow().setNavigationBarColor(Color.rgb(4,5,8));buildShell();showPage("APPS");}
    private boolean wide(){return getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE || getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density>=360;}
    private boolean wideUI(){return getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE || getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density>=650;}
    private void buildShell(){
        LinearLayout root=vertical();root.setBackgroundColor(Color.rgb(4,5,8));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(12),0,dp(14),0);top.setBackgroundColor(Color.rgb(7,8,12));
        TextView activities=txt("Activities",13,Color.WHITE);activities.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));activities.setPadding(0,dp(9),0,dp(7));top.addView(activities,new LinearLayout.LayoutParams(0,dp(40),1));
        TextView clock=txt(new java.text.SimpleDateFormat("EEE HH:mm",java.util.Locale.getDefault()).format(new java.util.Date()),12,Color.rgb(220,224,232));clock.setGravity(Gravity.CENTER);top.addView(clock,new LinearLayout.LayoutParams(0,dp(40),1));
        TextView desktop=txt("◉   ♙   ▣  SteamOS Desktop",11,Color.rgb(220,224,232));desktop.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);top.addView(desktop,new LinearLayout.LayoutParams(0,dp(40),1));
        root.addView(top);
        View topLine=new View(this);topLine.setBackgroundColor(Color.rgb(38,40,48));root.addView(topLine,new LinearLayout.LayoutParams(-1,dp(1)));
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.HORIZONTAL);body.setBackgroundColor(Color.rgb(5,6,9));
        dock=vertical();dock.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);dock.setPadding(0,dp(14),0,0);dock.setBackgroundColor(Color.rgb(8,9,13));body.addView(dock,new LinearLayout.LayoutParams(dp(58),-1));
        addDock("◈","HOME");addDock("🐧","LINUX");addDock("⌁","STREAM");addDock("✣","CONTROLS");addDock("▤","FILES");addDock("⚙","SETTINGS");
        LinearLayout main=vertical();main.setBackgroundColor(Color.rgb(5,6,9));body.addView(main,new LinearLayout.LayoutParams(0,-1,1));
        toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(12),dp(9),dp(14),dp(8));main.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=vertical();content.setPadding(dp(10),dp(7),dp(10),dp(20));scroll.addView(content);main.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        categoryPanel=vertical();categoryPanel.setPadding(dp(8),dp(20),dp(8),dp(8));categoryPanel.setBackgroundColor(Color.rgb(7,8,12));
        if(wideUI()){body.addView(categoryPanel,new LinearLayout.LayoutParams(dp(132),-1));}
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    private void addDock(String glyph,String target){
        LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setPadding(0,dp(8),0,dp(8));
        TextView icon=txt(glyph,23,Color.rgb(210,216,226));icon.setGravity(Gravity.CENTER);item.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
        item.setOnClickListener(v->showPage(target));dock.addView(item,new LinearLayout.LayoutParams(-1,-2));
    }
    private TextView tabView(String label,boolean selected){
        TextView t=txt(label,12,selected?Color.WHITE:Color.rgb(155,160,170));t.setGravity(Gravity.CENTER);t.setPadding(dp(9),dp(8),dp(9),dp(7));
        if(selected){t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));t.setBackground(shape(Color.rgb(205,207,214),Color.rgb(205,207,214)));t.setTextColor(Color.rgb(15,16,20));}
        return t;
    }
    private void showPage(String p){
        page=p;
        if(p.equals("HOME")||p.equals("APPS")){applicationsTab=p.equals("APPS");buildAppToolbar();renderAppBrowser();return;}
        toolbar.removeAllViews();TextView label=txt(p,12,Color.WHITE);label.setTypeface(Typeface.DEFAULT_BOLD);toolbar.addView(label);
        categoryPanel.setVisibility(View.GONE);
        content.removeAllViews();
        switch(p){case "STREAM":streamPage();break;case "LINUX":linuxPage();break;case "CONTROLS":controlsPage();break;case "FILES":filesPage();break;default:settingsPage();}
    }
    private void buildAppToolbar(){
        toolbar.removeAllViews();categoryPanel.setVisibility(wideUI()?View.VISIBLE:View.GONE);
        TextView windows=tabView("Windows",!applicationsTab);TextView apps=tabView("Applications",applicationsTab);
        windows.setOnClickListener(v->{applicationsTab=false;buildAppToolbar();renderAppBrowser();});
        apps.setOnClickListener(v->{applicationsTab=true;buildAppToolbar();renderAppBrowser();});
        toolbar.addView(windows);LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-2,-2);ap.leftMargin=dp(6);toolbar.addView(apps,ap);
        appSearch=new EditText(this);appSearch.setSingleLine(true);appSearch.setTextSize(12);appSearch.setTextColor(Color.WHITE);appSearch.setHintTextColor(Color.rgb(125,132,145));appSearch.setHint("Type to search…");appSearch.setPadding(dp(12),0,dp(10),0);appSearch.setBackground(shape(Color.rgb(17,19,25),Color.rgb(49,53,64)));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,dp(38),1);sp.leftMargin=dp(14);toolbar.addView(appSearch,sp);
        appSearch.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){if(applicationsTab)renderAppGrid(s.toString());}public void afterTextChanged(android.text.Editable e){}});
    }
    private String categoryFor(ResolveInfo r){
        ApplicationInfo a=r.activityInfo.applicationInfo;String n=(String.valueOf(r.loadLabel(getPackageManager()))+" "+a.packageName).toLowerCase(java.util.Locale.ROOT);
        if(android.os.Build.VERSION.SDK_INT>=26&&(a.category==ApplicationInfo.CATEGORY_GAME||(a.flags&ApplicationInfo.FLAG_IS_GAME)!=0))return "Games";
        if(has(n,"code","studio","termux","terminal","developer","github","ide"))return "Programming";
        if(has(n,"chrome","browser","firefox","discord","telegram","whatsapp","internet","web","edge"))return "Internet";
        if(has(n,"music","audio","video","youtube","vlc","camera","gallery","sound"))return "Sound & Video";
        if(has(n,"photo","image","paint","editor","draw","art"))return "Graphics";
        if(has(n,"docs","word","excel","office","writer","sheets","pdf"))return "Office";
        if(has(n,"calculator","clock","calendar","contacts","notes","recorder"))return "Accessories";
        if(has(n,"settings","files","manager","backup","system","storage"))return "System Tools";
        return "Other";
    }
    private boolean has(String value,String... terms){for(String term:terms)if(value.contains(term))return true;return false;}
    private void renderAppBrowser(){content.removeAllViews();if(!applicationsTab){content.addView(txt("Windows",19,Color.WHITE));gap(content,12);content.addView(txt("Android manages application windows separately. Open an installed application from the Applications view; it will appear in the system overview.",12,Color.rgb(155,160,170)));gap(content,12);Button b=button("OPEN APPLICATIONS");content.addView(b);b.setOnClickListener(v->{applicationsTab=true;buildAppToolbar();renderAppBrowser();});categoryPanel.setVisibility(View.GONE);return;}renderAppGrid(appSearch==null?"":appSearch.getText().toString());}
    private void renderCategories(){
        categoryPanel.removeAllViews();String[] categories={"All","Accessories","Games","Graphics","Internet","Office","Programming","Sound & Video","System Tools","Universal Access","Other"};
        TextView heading=txt("CATEGORIES",9,Color.rgb(125,132,145));heading.setPadding(dp(8),dp(2),0,dp(12));categoryPanel.addView(heading);
        for(String category:categories){TextView item=txt(category,11,category.equals(appCategory)?Color.WHITE:Color.rgb(170,175,185));item.setPadding(dp(8),dp(9),dp(4),dp(9));if(category.equals(appCategory))item.setBackground(shape(Color.rgb(27,30,38),Color.rgb(54,58,69)));item.setOnClickListener(v->{appCategory=category;renderAppGrid(appSearch==null?"":appSearch.getText().toString());renderCategories();});categoryPanel.addView(item);}
    }
    private void renderAppGrid(String filter){
        if(content==null)return;content.removeAllViews();
        if(!wideUI()){
            HorizontalScrollView categoriesScroll=new HorizontalScrollView(this);categoriesScroll.setHorizontalScrollBarEnabled(false);LinearLayout catRow=new LinearLayout(this);catRow.setGravity(Gravity.CENTER_VERTICAL);
            String[] cats={"All","Accessories","Games","Graphics","Internet","Office","Programming","Sound & Video","System Tools","Other"};
            for(String c:cats){TextView item=txt(c,10,c.equals(appCategory)?Color.WHITE:Color.rgb(145,151,163));item.setPadding(dp(9),dp(7),dp(9),dp(7));if(c.equals(appCategory))item.setBackground(shape(Color.rgb(38,41,50),Color.rgb(80,85,98)));item.setOnClickListener(v->{appCategory=c;renderAppGrid(appSearch==null?"":appSearch.getText().toString());});catRow.addView(item);}categoriesScroll.addView(catRow);content.addView(categoriesScroll);gap(content,8);
        }else renderCategories();
        if(!applicationsTab){return;}
        ArrayList<ResolveInfo> list=new ArrayList<>(launchables());Collections.sort(list,(a,b)->String.valueOf(a.loadLabel(getPackageManager())).compareToIgnoreCase(String.valueOf(b.loadLabel(getPackageManager()))));
        ArrayList<ResolveInfo> visible=new ArrayList<>();String q=filter==null?"":filter.trim().toLowerCase(java.util.Locale.ROOT);
        for(ResolveInfo r:list){String label=String.valueOf(r.loadLabel(getPackageManager()));if(!q.isEmpty()&&!label.toLowerCase(java.util.Locale.ROOT).contains(q))continue;String category=categoryFor(r);if(!appCategory.equals("All")&&!appCategory.equals(category))continue;visible.add(r);}
        int width=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);int cols=Math.max(3,Math.min(8,(width-(wideUI()?220:72))/104));int rows=(visible.size()+cols-1)/cols;int index=0;
        for(int ri=0;ri<rows;ri++){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);row.setOrientation(LinearLayout.HORIZONTAL);content.addView(row,new LinearLayout.LayoutParams(-1,-2));
            for(int ci=0;ci<cols;ci++){if(index>=visible.size())break;ResolveInfo info=visible.get(index++);ActivityInfo ai=info.activityInfo;
                LinearLayout tile=vertical();tile.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);tile.setPadding(dp(3),dp(8),dp(3),dp(10));
                ImageView icon=new ImageView(this);icon.setImageDrawable(info.loadIcon(getPackageManager()));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(52),dp(52));ip.gravity=Gravity.CENTER_HORIZONTAL;tile.addView(icon,ip);
                TextView name=txt(String.valueOf(info.loadLabel(getPackageManager())),10,Color.rgb(232,234,239));name.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);name.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.topMargin=dp(5);tile.addView(name,np);
                tile.setOnClickListener(v->{Intent launch=getPackageManager().getLaunchIntentForPackage(ai.packageName);if(launch!=null)try{startActivity(launch);}catch(Exception e){Toast.makeText(this,"Could not launch app",Toast.LENGTH_SHORT).show();}});
                LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.setMargins(dp(2),dp(1),dp(2),dp(1));row.addView(tile,tp);
            }
        }
        if(visible.isEmpty()){TextView empty=txt(q.isEmpty()?"No applications in this category.":"No matching applications.",12,Color.rgb(145,151,163));empty.setPadding(dp(8),dp(15),dp(8),dp(15));content.addView(empty);}
    }
    private void title(String eyebrow,String heading,String desc){content.addView(txt(eyebrow,10,cyan));gap(content,5);TextView h=txt(heading,27,Color.WHITE);h.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));content.addView(h);gap(content,4);content.addView(txt(desc,12,muted));gap(content,18);}
    private LinearLayout card(){LinearLayout c=vertical();c.setPadding(dp(16),dp(15),dp(16),dp(15));GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.argb(210,12,66,65),Color.argb(218,16,27,43),Color.argb(210,42,17,52)});d.setCornerRadius(dp(22));d.setStroke(dp(1),Color.argb(90,145,195,200));c.setBackground(d);content.addView(c);return c;}
    private LinearLayout tileGrid(){LinearLayout grid=new LinearLayout(this);grid.setOrientation(LinearLayout.VERTICAL);return grid;}
    private void addTile(LinearLayout grid,View tile,int index){LinearLayout row;if(index%2==0){row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);grid.addView(row);grid.setTag(row);}else{row=(LinearLayout)grid.getTag();}LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);}
    private void home(){
        title("CYBERDEX  /  GAME MODE","Your gaming space","Your library, apps and connected devices.");
        android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo();((android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);
        LinearLayout stats=card();stats.setOrientation(LinearLayout.HORIZONTAL);stats.addView(txt(String.format(java.util.Locale.US,"%.1f GB RAM FREE",mi.availMem/1073741824.0),12,cyan),new LinearLayout.LayoutParams(0,-2,1));stats.addView(txt(mi.lowMemory?"LOW MEMORY":"SYSTEM READY",10,Color.rgb(105,226,180)));gap(content,14);
        content.addView(txt("QUICK ACCESS",12,Color.WHITE));gap(content,6);
        LinearLayout shortcuts=tileGrid();content.addView(shortcuts);LinearLayout first=new LinearLayout(this);first.setOrientation(LinearLayout.HORIZONTAL);shortcuts.addView(first);
        addQuickTile(first,"🐧","LINUX DESKTOP","Debian on demand","LINUX");addQuickTile(first,"⌁","SCREEN SHARE","Nearby devices","STREAM");
        LinearLayout second=new LinearLayout(this);second.setOrientation(LinearLayout.HORIZONTAL);shortcuts.addView(second);
        addQuickTile(second,"⌘","CONTROLLER LAB","Gamepad settings","CONTROLS");addQuickTile(second,"▤","NETWORK FILES","Wi-Fi storage","FILES");
        gap(content,18);LinearLayout gameHeading=new LinearLayout(this);gameHeading.setGravity(Gravity.CENTER_VERTICAL);gameHeading.addView(txt("YOUR GAMES",15,Color.WHITE),new LinearLayout.LayoutParams(0,-2,1));gameHeading.addView(txt("LIBRARY  ↗",9,cyan));content.addView(gameHeading);gap(content,8);listAppsInto(content,true);
    }
    private void addQuickTile(LinearLayout row,String icon,String name,String desc,String target){LinearLayout c=vertical();c.setPadding(dp(15),dp(14),dp(12),dp(14));c.setBackground(shape(Color.argb(185,11,39,48),Color.argb(95,91,177,183)));TextView glyph=txt(icon,23,cyan);c.addView(glyph);gap(c,7);c.addView(txt(name,12,Color.WHITE));c.addView(txt(desc,10,muted));c.setOnClickListener(v->showPage(target));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(c,lp);}
    
    private void quick(String icon,String name,String desc,String target){LinearLayout c=card();c.setOrientation(LinearLayout.HORIZONTAL);TextView i=txt(icon,23,cyan);c.addView(i,new LinearLayout.LayoutParams(dp(42),-2));LinearLayout labels=vertical();labels.addView(txt(name,13,Color.WHITE));labels.addView(txt(desc,10,muted));c.addView(labels,new LinearLayout.LayoutParams(0,-2,1));c.addView(txt("›",25,cyan));c.setOnClickListener(v->showPage(target));}
    
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.BLACK);b.setTextSize(12);b.setBackground(shape(cyan,cyan));return b;}
    private List<ResolveInfo> launchables(){Intent i=new Intent(Intent.ACTION_MAIN);i.addCategory(Intent.CATEGORY_LAUNCHER);return getPackageManager().queryIntentActivities(i,0);}
    private void listLaunchables(boolean onlyGames){
        if(onlyGames){listAppsInto(content,true);return;}
        title("INSTALLED LIBRARY","Your apps","Search and launch apps installed on this device.");
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(muted);search.setHint("⌕  Search apps…");search.setTextSize(13);search.setPadding(dp(15),dp(9),dp(15),dp(9));search.setBackground(shape(Color.argb(170,12,29,42),Color.argb(100,80,170,180)));content.addView(search);
        gap(content,10);LinearLayout results=vertical();content.addView(results);listAppsInto(results,false,"");
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){listAppsInto(results,false,s.toString());}public void afterTextChanged(android.text.Editable e){}});
    }
    private void listAppsInto(LinearLayout target,boolean onlyGames){listAppsInto(target,onlyGames,"");}
    private void listAppsInto(LinearLayout target,boolean onlyGames,String filter){
        ArrayList<ResolveInfo> list=new ArrayList<>(launchables());Collections.sort(list,(a,b)->String.valueOf(a.loadLabel(getPackageManager())).compareToIgnoreCase(String.valueOf(b.loadLabel(getPackageManager()))));
        int shown=0;LinearLayout row=null;boolean two=wide();
        for(ResolveInfo r:list){ActivityInfo ai=r.activityInfo;String appLabel=String.valueOf(r.loadLabel(getPackageManager()));if(filter.length()>0&&!appLabel.toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT)))continue;boolean game=android.os.Build.VERSION.SDK_INT>=26 && (ai.applicationInfo.category==ApplicationInfo.CATEGORY_GAME || (ai.applicationInfo.flags&ApplicationInfo.FLAG_IS_GAME)!=0);if(onlyGames&&!game)continue;
            LinearLayout tile=new LinearLayout(this);tile.setGravity(Gravity.CENTER_VERTICAL);tile.setPadding(dp(13),dp(13),dp(10),dp(13));
            GradientDrawable gd=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.argb(205,10,58,59),Color.argb(220,18,27,42),Color.argb(205,42,17,48)});gd.setCornerRadius(dp(20));gd.setStroke(dp(1),Color.argb(90,125,170,180));tile.setBackground(gd);
            ImageView icon=new ImageView(this);icon.setImageDrawable(r.loadIcon(getPackageManager()));tile.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));
            LinearLayout labels=vertical();labels.setPadding(dp(12),0,0,0);TextView name=txt(String.valueOf(r.loadLabel(getPackageManager())),13,Color.WHITE);name.setMaxLines(1);name.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(name);TextView kind=txt(game?"GAME":"APP",9,game?Color.rgb(255,112,203):Color.rgb(82,226,190));kind.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));kind.setPadding(dp(7),dp(3),dp(7),dp(3));kind.setBackground(shape(Color.argb(55,game?210:35,game?45:175,game?145:125),Color.argb(80,game?230:70,game?80:220,game?170:170)));LinearLayout.LayoutParams kp=new LinearLayout.LayoutParams(-2,-2);kp.topMargin=dp(5);labels.addView(kind,kp);tile.addView(labels,new LinearLayout.LayoutParams(0,-2,1));tile.addView(txt("•••",12,muted));
            tile.setOnClickListener(v->{Intent launch=getPackageManager().getLaunchIntentForPackage(ai.packageName);if(launch!=null)try{startActivity(launch);}catch(Exception e){Toast.makeText(this,"Could not launch app",Toast.LENGTH_SHORT).show();}});
            if(!two){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);target.addView(tile,lp);}else{if(shown%2==0){row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);target.addView(row);}LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);}
            shown++;
        }
        if(shown==0)target.addView(txt(onlyGames?"No games identified yet. Open APPS to browse installed apps.":"No launchable apps found.",12,muted));
        if(two&&shown%2==1&&row!=null){View spacer=new View(this);row.addView(spacer,new LinearLayout.LayoutParams(0,dp(1),1));}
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
