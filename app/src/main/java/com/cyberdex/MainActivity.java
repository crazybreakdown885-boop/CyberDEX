package com.cyberdex;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public class MainActivity extends Activity {
    private static final int CAPTURE_REQUEST = 71;
    private int bitrate = 900000, maxWidth = 854, fps = 30;
    private String transport = "AUTO";
    private final int bg = Color.rgb(4,8,13), cyan = Color.rgb(0,220,255), amber = Color.rgb(255,178,55);
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable panel() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.rgb(9,18,27)); d.setCornerRadius(dp(3)); d.setStroke(dp(1), Color.rgb(0,105,135)); return d;
    }
    private TextView label(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE); return t;
    }
    private Button action(String value, boolean primary, Runnable click) {
        Button b = new Button(this); b.setText(value); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? Color.BLACK : cyan);
        GradientDrawable d = new GradientDrawable(); d.setColor(primary ? cyan : Color.rgb(15,31,43));
        d.setCornerRadius(dp(3)); d.setStroke(dp(1), primary ? cyan : Color.rgb(0,130,165));
        b.setBackground(d); b.setOnClickListener(v -> click.run()); return b;
    }
    private LinearLayout card(String heading) {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14),dp(12),dp(14),dp(12)); box.setBackground(panel());
        TextView h=label("/// "+heading,12,amber); h.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        box.addView(h); return box;
    }
    private void addGap(LinearLayout root, int h) { View v=new View(this); root.addView(v,new LinearLayout.LayoutParams(1,dp(h))); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg); getWindow().setNavigationBarColor(bg);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(20),dp(18),dp(24)); root.setBackgroundColor(bg); scroll.addView(root);
        TextView over=label("NIGHT CITY  //  LOCAL DISPLAY NETWORK",10,cyan); over.setLetterSpacing(.16f); root.addView(over);
        addGap(root,12);
        TextView title=label("cyberDEX",34,Color.WHITE); title.setTypeface(Typeface.MONOSPACE,Typeface.BOLD); root.addView(title);
        TextView sub=label("NEURAL LINK  /  SCREEN TRANSMISSION",10,Color.LTGRAY); root.addView(sub);
        addGap(root,18);
        LinearLayout status=card("SYSTEM STATUS"); status.addView(label("● CORE READY     ● AES-GCM     ● H.264",11,cyan)); root.addView(status);
        addGap(root,12);
        LinearLayout net=card("01  /  TRANSPORT");
        Spinner mode=new Spinner(this);
        mode.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"AUTO  •  WI-FI / USB RNDIS","LOCAL WI-FI","USB NETWORK / RNDIS"}));
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id) { transport=pos==1?"WIFI":pos==2?"USB":"AUTO"; }
        });
        net.addView(mode); net.addView(label("USB mode uses the Android RNDIS network interface. Cable-only data transfer is not assumed.",10,Color.LTGRAY));
        root.addView(net); addGap(root,12);
        LinearLayout quality=card("02  /  VIDEO PROFILE");
        Spinner profile=new Spinner(this);
        profile.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"LOW LATENCY  •  640 px / 24 FPS","BALANCED  •  854 px / 30 FPS","DETAIL  •  1280 px / 30 FPS"}));
        profile.setSelection(1);
        profile.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id) {
                if(pos==0){maxWidth=640;fps=24;bitrate=550000;}
                else if(pos==1){maxWidth=854;fps=30;bitrate=1000000;}
                else{maxWidth=1280;fps=30;bitrate=1800000;}
            }
        });
        quality.addView(profile); quality.addView(label("Hardware H.264 encoder • adaptive bitrate • aspect-ratio fit",10,Color.LTGRAY));
        root.addView(quality); addGap(root,12);
        LinearLayout run=card("03  /  SESSION");
        run.addView(action("▶  TRANSMIT THIS SCREEN",true,()->{
            try { MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
                startActivityForResult(m.createScreenCaptureIntent(),CAPTURE_REQUEST);
            } catch(Exception e){ toast("Capture unavailable: "+e.getMessage()); }
        }));
        addGap(run,8);
        run.addView(action("▣  OPEN RECEIVER",false,()->startActivity(new Intent(this,ReceiverActivity.class))));
        root.addView(run); addGap(root,14);
        TextView foot=label("CYBERDEX // PRIVATE LAN // NO CLOUD RELAY",9,Color.GRAY); foot.setGravity(Gravity.CENTER); root.addView(foot);
        setContentView(scroll);
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=CAPTURE_REQUEST) return;
        if(result!=RESULT_OK || data==null){toast("Screen capture permission denied.");return;}
        LinearLayout fields=new LinearLayout(this); fields.setOrientation(LinearLayout.VERTICAL); fields.setPadding(dp(20),dp(8),dp(20),0);
        EditText host=new EditText(this); host.setSingleLine(true); host.setHint("Receiver IP address"); host.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        EditText pin=new EditText(this); pin.setSingleLine(true); pin.setHint("6-digit pairing PIN"); pin.setInputType(InputType.TYPE_CLASS_NUMBER);
        fields.addView(host); fields.addView(pin);
        new AlertDialog.Builder(this).setTitle("ESTABLISH LINK").setMessage("Open Receiver on the other device. Enter its IP and pairing PIN.")
            .setView(fields).setNegativeButton("CANCEL",null).setPositiveButton("CONNECT",(d,w)->{
                String h=host.getText().toString().trim(), p=pin.getText().toString().trim();
                if(h.isEmpty()||p.length()!=6){toast("Enter a valid IP and 6-digit PIN.");return;}
                Intent s=new Intent(this,SenderService.class);
                s.putExtra(SenderService.EXTRA_RESULT_CODE,result); s.putExtra(SenderService.EXTRA_DATA,data);
                s.putExtra(SenderService.EXTRA_HOST,h); s.putExtra(SenderService.EXTRA_PIN,p);
                s.putExtra(SenderService.EXTRA_BITRATE,bitrate); s.putExtra(SenderService.EXTRA_MAX_WIDTH,maxWidth); s.putExtra(SenderService.EXTRA_FPS,fps);
                if(android.os.Build.VERSION.SDK_INT>=26) startForegroundService(s); else startService(s);
                toast("Starting transmission…");
            }).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
