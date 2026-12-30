package com.xz1.reader;
import android.content.*;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
final class CredentialsStore {
 static final String ALIAS="xz1-reader-webdav";
 static final class Saved {
  final String url,user,password;
  Saved(String url,String user,String password){this.url=url;this.user=user;this.password=password;}
  Dav connection(){return new Dav(url,user,password);}
  boolean matches(String address,String account){try{return user.equals(account)&&new Dav(address,account,"").root.equals(new Dav(url,user,"").root);}catch(Exception e){return false;}}
 }
 static javax.crypto.SecretKey key(String alias,boolean create)throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(alias)){if(!create)throw new GeneralSecurityException("Missing key");KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());kg.generateKey();}return (javax.crypto.SecretKey)ks.getKey(alias,null);}
 static void forgetKey(String alias){try{if(!alias.equals(ALIAS)&&!alias.startsWith(ALIAS+"-"))return;KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(alias))ks.deleteEntry(alias);}catch(Exception ignored){}}
 static synchronized void save(Context c,String url,String user,String password)throws Exception{if(password.isEmpty())throw new IllegalArgumentException("应用密码不能为空");new Dav(url,user,password);SharedPreferences p=c.getSharedPreferences("dav",0);String previous=p.getString("keyAlias",ALIAS),alias=ALIAS+"-"+java.util.UUID.randomUUID();boolean committed=false;try{Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.ENCRYPT_MODE,key(alias,true));ci.updateAAD((url+"\n"+user).getBytes(StandardCharsets.UTF_8));byte[] data=ci.doFinal(password.getBytes(StandardCharsets.UTF_8));if(!p.edit().putString("url",url).putString("user",user).putString("iv",Base64.encodeToString(ci.getIV(),Base64.NO_WRAP)).putString("cipher",Base64.encodeToString(data,Base64.NO_WRAP)).putString("keyAlias",alias).commit())throw new IOException("本机未能保存账号，请重试");committed=true;forgetKey(previous);}finally{if(!committed)forgetKey(alias);}}
 static boolean hasProfile(Context c){return !c.getSharedPreferences("dav",0).getString("url","").isEmpty();}
 static synchronized Saved read(Context c)throws Exception{SharedPreferences p=c.getSharedPreferences("dav",0);String url=p.getString("url","");if(url.isEmpty())return null;Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");String alias=p.getString("keyAlias",ALIAS);if(!alias.equals(ALIAS)&&!alias.startsWith(ALIAS+"-"))throw new GeneralSecurityException("Invalid key alias");ci.init(Cipher.DECRYPT_MODE,key(alias,false),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));if(!alias.equals(ALIAS))ci.updateAAD((url+"\n"+p.getString("user","")).getBytes(StandardCharsets.UTF_8));String pass=new String(ci.doFinal(Base64.decode(p.getString("cipher",""),Base64.NO_WRAP)),StandardCharsets.UTF_8);if(pass.isEmpty())throw new GeneralSecurityException("Empty password");return new Saved(url,p.getString("user",""),pass);}
 static Dav load(Context c)throws Exception{Saved s=read(c);return s==null?null:s.connection();}
 static synchronized void clear(Context c)throws Exception{SharedPreferences p=c.getSharedPreferences("dav",0);String alias=p.getString("keyAlias",ALIAS);if(!p.edit().clear().commit())throw new IOException("本机未能清除账号，请重试");forgetKey(alias);forgetKey(ALIAS);}
}
