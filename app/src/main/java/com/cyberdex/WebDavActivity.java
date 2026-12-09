package com.cyberdex;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import okhttp3.*;

public class WebDavActivity extends Activity {
    EditText url,user,pass; LinearLayout rows; final ArrayList<Item> items=new ArrayList<>(); Item selected; byte[] pending;
    final OkHttpClient http=new OkHttpClient.Builder().followRedirects(true).build();
    static class Item{String name,href;boolean directory;Item(String n,String h,boolean d){name=n;href=h;directory=d;}}
    @Override public void onCreate(Bundle b){super.onCreate(b);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(14,14,14,14);root.setBackgroundColor(Color.rgb(7,10,16));
        TextView h=new TextView(this);h.setText("WEBDAV NETWORK STORAGE");h.setTextColor(Color.rgb(72,220,255));h.setTextSize(18);root.addView(h);
        url=field("https://server:port/remote.php/dav/files/user/");user=field("Username");pass=field("Password");pass.setInputType(129);root.addView(url);root.addView(user);root.addView(pass);
        Button connect=new Button(this);connect.setText("CONNECT / REFRESH");root.addView(connect);connect.setOnClickListener(v->load());
        ScrollView sc=new ScrollView(this);rows=new LinearLayout(this);rows.setOrientation(1);sc.addView(rows);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        rows.addView(label("Enter a WebDAV HTTPS URL and credentials to browse the remote folder."));
    }
    EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.GRAY);return e;}
    TextView label(String s){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setPadding(10,12,10,12);return t;}
    String auth(){return "Basic "+android.util.Base64.encodeToString((user.getText().toString()+":"+pass.getText().toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);}
    Request.Builder request(String target){return new Request.Builder().url(target).header("Authorization",auth());}
    void load(){String base=url.getText().toString().trim();if(!base.startsWith("https://")){Toast.makeText(this,"Use HTTPS for protected network storage.",Toast.LENGTH_LONG).show();return;}
        rows.removeAllViews();rows.addView(label("Connecting…"));new Thread(()->{try{
            String xml="<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/><d:getcontentlength/></d:prop></d:propfind>";
            RequestBody body=RequestBody.create(MediaType.parse("application/xml; charset=utf-8"),xml);
            Request req=request(base).header("Depth","1").method("PROPFIND",body).build();
            try(Response response=http.newCall(req).execute()){if(response.code()!=207&&response.code()!=200)throw new IOException("WebDAV HTTP "+response.code());
                DocumentBuilderFactory dbf=DocumentBuilderFactory.newInstance();dbf.setNamespaceAware(true);
                Document doc=dbf.newDocumentBuilder().parse(new ByteArrayInputStream(response.body().bytes()));NodeList responses=doc.getElementsByTagNameNS("DAV:","response");ArrayList<Item> found=new ArrayList<>();String rootPath=new URL(base).getPath();
                for(int i=0;i<responses.getLength();i++){Element el=(Element)responses.item(i);NodeList hs=el.getElementsByTagNameNS("DAV:","href");if(hs.getLength()==0)continue;String href=hs.item(0).getTextContent();String decoded=URLDecoder.decode(href,"UTF-8");if(decoded.equals(rootPath)||decoded.equals(rootPath+"/"))continue;NodeList dirs=el.getElementsByTagNameNS("DAV:","collection");String clean=decoded.replaceAll("/+$","");String name=clean.substring(clean.lastIndexOf('/')+1);found.add(new Item(name,href,dirs.getLength()>0));}
                runOnUiThread(()->{items.clear();items.addAll(found);rows.removeAllViews();if(found.isEmpty())rows.addView(label("No files found."));for(Item it:found){TextView t=label((it.directory?"📁  ":"📄  ")+it.name);rows.addView(t);t.setOnClickListener(v->{if(it.directory){try{url.setText(new URL(new URL(base),it.href).toString());load();}catch(Exception ignored){}}else download(it,base);});}});
            }
        }catch(Exception e){runOnUiThread(()->{rows.removeAllViews();rows.addView(label("Connection failed: "+e.getMessage()));});}},"webdav-list").start();
    }
    void download(Item it,String base){new Thread(()->{try{URL target=new URL(new URL(base),it.href);Request req=request(target.toString()).get().build();try(Response response=http.newCall(req).execute()){if(!response.isSuccessful())throw new IOException("HTTP "+response.code());pending=response.body().bytes();runOnUiThread(()->{selected=it;Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.setType("*/*");save.putExtra(Intent.EXTRA_TITLE,it.name);save.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(save,81);});}}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Download failed: "+e.getMessage(),Toast.LENGTH_LONG).show());}},"webdav-download").start();}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==81&&c==RESULT_OK&&d!=null&&pending!=null){try(OutputStream o=getContentResolver().openOutputStream(d.getData())){o.write(pending);Toast.makeText(this,"File saved.",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}pending=null;}}
}
