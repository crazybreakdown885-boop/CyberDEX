package com.cyberdex;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.graphics.Color;
import android.widget.LinearLayout;
import android.widget.TextView;

/** In-app browser for the local code-server IDE running inside Debian. */
public final class LinuxWebActivity extends Activity {
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.rgb(7,10,16));getWindow().setNavigationBarColor(Color.rgb(7,10,16));LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(7,10,16));TextView h=new TextView(this);String target=getIntent().getStringExtra("url");boolean discord=target!=null&&target.startsWith("https://discord.com");boolean vnc=getIntent().getBooleanExtra("mode","").equals("vnc");h.setText(discord?"cyberDEX  /  DISCORD WEB":vnc?"cyberDEX  /  LINUX DESKTOP":"cyberDEX  /  CODE SERVER");h.setTextColor(Color.rgb(72,220,255));h.setPadding(14,10,14,10);root.addView(h);WebView web=new WebView(this);web.setWebViewClient(new WebViewClient());web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);web.loadUrl(target==null?"http://127.0.0.1:8080":target);}
}
