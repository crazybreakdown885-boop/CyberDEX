package com.cyberdex;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import java.io.*;

public class LinuxTerminalActivity extends Activity {
    private TextView output; private EditText command; private Process process; private BufferedWriter stdin;
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.rgb(7,10,16));getWindow().setNavigationBarColor(Color.rgb(7,10,16));
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(14,12,14,12);root.setBackgroundColor(Color.rgb(7,10,16));
        TextView head=new TextView(this);head.setText("cyberDEX  /  DEBIAN TERMINAL");head.setTextColor(Color.rgb(72,220,255));head.setTextSize(14);root.addView(head);
        ScrollView scroll=new ScrollView(this);output=new TextView(this);output.setTextColor(Color.rgb(220,230,240));output.setTextSize(12);output.setTextIsSelectable(true);output.setPadding(4,12,4,12);scroll.addView(output);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);command=new EditText(this);command.setSingleLine(true);command.setTextColor(Color.WHITE);command.setHintTextColor(Color.GRAY);command.setHint("Enter Linux command");bar.addView(command,new LinearLayout.LayoutParams(0,-2,1));
        Button send=new Button(this);send.setText("RUN");bar.addView(send);root.addView(bar);setContentView(root);
        send.setOnClickListener(v->sendCommand());command.setOnEditorActionListener((v,a,e)->{sendCommand();return true;});
        try{process=new LinuxRuntime(this).startShell();stdin=new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));append("Debian session started. Type commands below.\n");new Thread(()->{try(BufferedReader r=new BufferedReader(new InputStreamReader(process.getInputStream()))){String line;while((line=r.readLine())!=null){String x=line;runOnUiThread(()->append(x+"\n"));}}catch(Exception e){runOnUiThread(()->append("\n[session closed] "+e.getMessage()));}},"cyberdex-linux-output").start();}
        catch(Exception e){append("Could not start Debian: "+e.getMessage());}
    }
    private void sendCommand(){String s=command.getText().toString();if(s.trim().isEmpty()||stdin==null)return;try{stdin.write(s);stdin.newLine();stdin.flush();command.setText("");}catch(Exception e){append("Input error: "+e.getMessage()+"\n");}}
    private void append(String s){output.append(s);output.post(()->((ScrollView)output.getParent()).fullScroll(ScrollView.FOCUS_DOWN));}
    @Override protected void onDestroy(){if(process!=null)process.destroy();super.onDestroy();}
}
