package com.cyberdex;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

/** On-demand ARM64 Debian userspace in app-private storage. */
public final class LinuxRuntime {
    public interface Callback { void onProgress(String message); void onReady(); void onError(String message); }
    private static final String PROOT="https://github.com/upleung/proot-releases/releases/latest/download/proot-v5.5.0-aarch64-static";
    private static final String ROOTFS="https://github.com/termux/proot-distro/releases/download/v4.17.3/debian-bookworm-aarch64-pd-v4.17.3.tar.xz";
    private final File base,root,proot;
    private volatile boolean installing=false;
    public LinuxRuntime(Context c){base=new File(c.getFilesDir(),"linux");root=new File(base,"rootfs");proot=new File(base,"proot");}
    public boolean isInstalled(){return proot.isFile()&&new File(root,"bin/bash").exists();}
    public synchronized void install(Callback cb){
        if(installing)return;installing=true;
        new Thread(()->{try{
            base.mkdirs();
            if(!proot.exists()){cb.onProgress("Baixando PRoot ARM64…");download(PROOT,proot);}
            if(!new File(root,"bin/bash").exists()){
                File archive=new File(base,"debian-rootfs.tar.xz");cb.onProgress("Baixando Debian Bookworm ARM64…");download(ROOTFS,archive);
                cb.onProgress("Extraindo Debian…");extract(archive,root);archive.delete();
            }
            proot.setExecutable(true,false);cb.onReady();
        }catch(Exception e){cb.onError(e.getMessage()==null?e.toString():e.getMessage());}finally{installing=false;}},"cyberdex-linux-install").start();
    }
    private static void download(String url,File out)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(true);c.setRequestProperty("User-Agent","cyberDEX/0.2");
        if(c.getResponseCode()!=200)throw new IOException("Download HTTP "+c.getResponseCode());
        try(InputStream in=c.getInputStream();FileOutputStream f=new FileOutputStream(out)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)f.write(b,0,n);}finally{c.disconnect();}
    }
    private static void extract(File archive,File dest)throws Exception{
        File tmp=new File(dest.getParentFile(),"rootfs-new");deleteTree(tmp);tmp.mkdirs();String base=tmp.getCanonicalPath()+File.separator;
        try(InputStream raw=new BufferedInputStream(new FileInputStream(archive));XZCompressorInputStream xz=new XZCompressorInputStream(raw);TarArchiveInputStream tar=new TarArchiveInputStream(xz)){
            TarArchiveEntry e;byte[] buf=new byte[32768];while((e=tar.getNextTarEntry())!=null){File out=new File(tmp,e.getName());String path=out.getCanonicalPath();if(!path.startsWith(base))throw new IOException("Unsafe path in rootfs archive");if(e.isDirectory()){out.mkdirs();continue;}File parent=out.getParentFile();if(parent!=null)parent.mkdirs();
                if(e.isSymbolicLink()){Files.deleteIfExists(out.toPath());Files.createSymbolicLink(out.toPath(),Paths.get(e.getLinkName()));continue;}
                if(e.isFile()){try(FileOutputStream f=new FileOutputStream(out)){int n;while((n=tar.read(buf))!=-1)f.write(buf,0,n);}out.setExecutable((e.getMode()&0111)!=0,false);}
            }
        }
        deleteTree(dest);if(!tmp.renameTo(dest))throw new IOException("Could not activate Debian rootfs");
    }
    public Process startShell()throws Exception{
        if(!isInstalled())throw new IOException("Debian is not installed");
        ProcessBuilder b=new ProcessBuilder(proot.getAbsolutePath(),"--kill-on-exit","-0","-r",root.getAbsolutePath(),"-b","/dev","-b","/proc","-b","/sys","-b","/storage","-b","/system","-b","/apex","-w","/root","/usr/bin/env","HOME=/root","TERM=xterm-256color","PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin","/bin/bash","-l");
        b.directory(base);b.redirectErrorStream(true);return b.start();
    }
    private static void deleteTree(File f){if(!f.exists())return;File[] children=f.listFiles();if(children!=null)for(File x:children)deleteTree(x);f.delete();}
}
