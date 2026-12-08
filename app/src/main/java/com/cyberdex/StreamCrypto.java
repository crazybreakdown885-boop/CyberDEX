package com.cyberdex;

import java.security.MessageDigest;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class StreamCrypto {
    private StreamCrypto() {}
    public static SecretKey deriveKey(String pin, byte[] salt) throws Exception {
        if(pin==null || !pin.matches("[0-9]{6}")) throw new IllegalArgumentException("PIN must contain six digits");
        PBEKeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,100000,256);
        try { byte[] raw=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); return new SecretKeySpec(raw,"AES"); }
        finally { spec.clearPassword(); }
    }
    public static byte[] proof(SecretKey key) throws Exception {
        Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(key.getEncoded(),"HmacSHA256"));
        return mac.doFinal("cyberDEX-pairing-v2".getBytes("UTF-8"));
    }
    public static boolean proofMatches(SecretKey key,byte[] received) throws Exception { return MessageDigest.isEqual(proof(key),received); }
    private static byte[] nonce(byte[] prefix,long counter) {
        if(prefix==null||prefix.length!=4) throw new IllegalArgumentException("Invalid nonce prefix");
        byte[] n=new byte[12]; System.arraycopy(prefix,0,n,0,4);
        for(int i=0;i<8;i++) n[4+i]=(byte)(counter >>> (56-i*8)); return n;
    }
    public static byte[] encrypt(SecretKey key,byte[] prefix,long counter,byte[] clear) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,nonce(prefix,counter))); return c.doFinal(clear);
    }
    public static byte[] decrypt(SecretKey key,byte[] prefix,long counter,byte[] encrypted) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,nonce(prefix,counter))); return c.doFinal(encrypted);
    }
}
