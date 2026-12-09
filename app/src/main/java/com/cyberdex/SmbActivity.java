package com.cyberdex;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.*;
import jcifs.CIFSContext;
import jcifs.config.PropertyConfiguration;
import jcifs.context.BaseContext;
import jcifs.smb.NtlmPasswordAuthenticator;
import jcifs.smb.SmbFile;

/** SMB share browser using jCIFS-NG; all network I/O runs off the UI thread. */
public final class SmbActivity extends Activity {
    private EditText host,share,user,domain,password;
    private LinearLayout listing;
    private TextView status;
    private String currentPath="";
    private volatile String pendingUrl;
    private String pendingName;
    private CIFSContext context;
    private final int SAVE=73, PICK_UPLOAD=74;
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.rgb(7,10,16));getWindow().setNavigationBarColor(Color.rgb(7,10,16));
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(14,12,14,12);root.setBackgroundColor(Color.rgb(7,10,16));
        TextView h=label("cyberDEX  /  SMB NETWORK STORAGE",18,0xff48dcff);root.addView(h);
        host=field("Server IP or hostname (e.g. 192.168.1.10)");share=field("Share name (e.g. Public)");user=field("Username (blank for guest)");domain=field("Domain / WORKGROUP (optional)");password=field("Password");password.setInputType(129);
        root.addView(host);root.addView(share);root.addView(user);root.addView(domain);root.addView(password);
        Button connect=new Button(this);connect.setText("CONNECT TO SMB SHARE");root.addView(connect);connect.setOnClickListener(v->{currentPath="";connectAndList();});
        Button upload=new Button(this);upload.setText("UPLOAD FILE TO CURRENT FOLDER");root.addView(upload);upload.setOnClickListener(v->{if(context==null){status.setText("Connect to a share first.");return;}Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.addCategory(Intent.CATEGORY_OPENABLE);pick.setType("*/*");startActivityForResult(pick,PICK_UPLOAD);});
        status=label("Supports SMB2/SMB3 network shares. Use a reachable server on the same network.",11,Color.LTGRAY);root.addView(status);
        ScrollView sc=new ScrollView(this);listing=new LinearLayout(this);listing.setOrientation(1);sc.addView(listing);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.GRAY);return e;}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(8,10,8,10);return t;}
    private String baseUrl(){String h=host.getText().toString().trim(),sh=share.getText().toString().trim();if(h.isEmpty()||sh.isEmpty())throw new IllegalArgumentException("Enter server and share name");if(h.contains("/")||sh.contains("/")||h.contains("@"))throw new IllegalArgumentException("Invalid server/share");return "smb://"+h+"/"+sh+"/";}
    private CIFSContext makeContext()throws Exception{Properties p=new Properties();p.setProperty("jcifs.smb.client.minVersion","SMB202");p.setProperty("jcifs.smb.client.maxVersion","SMB311");p.setProperty("jcifs.smb.client.connTimeout","8000");p.setProperty("jcifs.smb.client.responseTimeout","12000");CIFSContext c=new BaseContext(new PropertyConfiguration(p));String u=user.getText().toString(),pw=password.getText().toString(),d=domain.getText().toString();if(!u.isEmpty())c=c.withCredentials(new NtlmPasswordAuthenticator(d,u,pw));else c=c.withGuestCrendentials();return c;}
    private void connectAndList(){final String base;try{base=baseUrl();}catch(Exception e){status.setText(e.getMessage());return;}final String path=currentPath;status.setText("Connecting to "+base+path);listing.removeAllViews();new Thread(()->{try{CIFSContext ctx=makeContext();SmbFile dir=new SmbFile(base+path,ctx);SmbFile[] files=dir.listFiles();Arrays.sort(files,(a,b)->{try{int order=Boolean.compare(!a.isDirectory(),!b.isDirectory());return order!=0?order:a.getName().compareToIgnoreCase(b.getName());}catch(Exception e){return 0;}});runOnUiThread(()->{context=ctx;listing.removeAllViews();if(!path.isEmpty()){TextView up=label("⬆  ..",14,0xff48dcff);listing.addView(up);up.setOnClickListener(v->{int x=currentPath.lastIndexOf('/',Math.max(0,currentPath.length()-2));currentPath=x<0?"":currentPath.substring(0,x+1);connectAndList();});}if(files.length==0)listing.addView(label("Folder is empty.",12,Color.WHITE));for(SmbFile f:files){try{String n=f.getName();boolean d=f.isDirectory();TextView row=label((d?"📁  ":"📄  ")+n,14,Color.WHITE);listing.addView(row);row.setOnClickListener(v->{if(d){currentPath+=n.endsWith("/")?n:n+"/";connectAndList();}else download(base+currentPath+n,n,ctx);});}catch(Exception ignored){}}status.setText("Connected • "+files.length+" item(s)");});}catch(Exception e){runOnUiThread(()->status.setText("SMB error: "+e.getMessage()));}},"cyberdex-smb-list").start();}
    private void download(String url,String name,CIFSContext ctx){pendingUrl=url;pendingName=name;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,SAVE);}
    private void uploadToShare(android.net.Uri source){
        final String target;final CIFSContext ctx=context;
        try{target=baseUrl()+currentPath;}catch(Exception e){status.setText(e.getMessage());return;}
        status.setText("Uploading file…");
        new Thread(()->{String name="upload.bin";try{
            android.database.Cursor cur=getContentResolver().query(source,null,null,null,null);
            if(cur!=null){int ix=cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(cur.moveToFirst()&&ix>=0)name=cur.getString(ix);cur.close();}
            try(InputStream in=getContentResolver().openInputStream(source);SmbFile dest=new SmbFile(target+name,ctx);OutputStream out=dest.openOutputStream()){
                if(in==null||out==null)throw new IOException("Could not open file stream");
                byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            }
            String done=name;runOnUiThread(()->{status.setText("Uploaded "+done);connectAndList();});
        }catch(Exception e){String msg=e.getMessage();runOnUiThread(()->status.setText("Upload failed: "+msg));}},"cyberdex-smb-upload").start();
    }
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==PICK_UPLOAD&&c==RESULT_OK&&d!=null&&context!=null){uploadToShare(d.getData());return;}if(r==SAVE&&c==RESULT_OK&&d!=null&&pendingUrl!=null){final String url=pendingUrl,name=pendingName;final android.net.Uri dest=d.getData();final CIFSContext ctx=context;status.setText("Downloading "+name+"…");new Thread(()->{try(SmbFile f=new SmbFile(url,ctx);InputStream in=f.openInputStream();OutputStream out=getContentResolver().openOutputStream(dest)){if(out==null)throw new IOException("Could not open destination");byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);runOnUiThread(()->status.setText("Saved "+name));}catch(Exception e){runOnUiThread(()->status.setText("Download failed: "+e.getMessage()));}finally{pendingUrl=null;}},"cyberdex-smb-download").start();}}
}
