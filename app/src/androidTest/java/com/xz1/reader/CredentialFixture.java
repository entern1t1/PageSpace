package com.xz1.reader;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import android.security.keystore.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
/** Runs only against a disposable emulator with a synthetic profile. */
public class CredentialFixture extends Instrumentation {
 static final String URL="https://10.0.2.2:18443/books/", USER="test-account", PASS="synthetic-pass-7321";
 Bundle args; int checks; OfflineFirstFixture offline;
 @Override public void onCreate(Bundle b){super.onCreate(b);args=b;start();}
 void ok(boolean value){if(!value)throw new AssertionError("check "+(checks+1));checks++;}
 void legacy(Context c)throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias("xz1-reader-webdav"))ks.deleteEntry("xz1-reader-webdav");KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder("xz1-reader-webdav",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.ENCRYPT_MODE,kg.generateKey());byte[] data=ci.doFinal(PASS.getBytes(StandardCharsets.UTF_8));ok(c.getSharedPreferences("dav",0).edit().clear().putString("url",URL).putString("user",USER).putString("iv",Base64.encodeToString(ci.getIV(),Base64.NO_WRAP)).putString("cipher",Base64.encodeToString(data,Base64.NO_WRAP)).commit());}
 @Override public void callActivityOnResume(android.app.Activity a){if(offline!=null)offline.beforeResume(a);super.callActivityOnResume(a);}
 @Override public void onStart(){Bundle result=new Bundle();try{Context c=getTargetContext();String phase=args.getString("phase","seed");if(phase.equals("offline-first")){offline=new OfflineFirstFixture(this);result.putString("stream",offline.run());finish(0,result);return;}if(phase.equals("seed")){legacy(c);}else if(phase.equals("upgrade")){CredentialsStore.Saved s=CredentialsStore.read(c);ok(s!=null&&s.password.equals(PASS));ok(s.matches(URL,USER));ok(s.matches(URL.substring(0,URL.length()-1),USER));ok(!s.matches(URL,"other"));ok(!s.matches("https://example.invalid/books/",USER));ok(CredentialsStore.load(c)!=null);String old=c.getSharedPreferences("dav",0).getString("cipher","");try{CredentialsStore.save(c,URL,USER,"");throw new AssertionError("empty saved");}catch(IllegalArgumentException expected){checks++;}ok(old.equals(c.getSharedPreferences("dav",0).getString("cipher","")));CredentialsStore.save(c,URL,USER,PASS);ok(!old.equals(c.getSharedPreferences("dav",0).getString("cipher","")));ok(CredentialsStore.read(c).password.equals(PASS));ok(!c.getSharedPreferences("dav",0).getAll().toString().contains(PASS));}else if(phase.equals("restart")){ok(CredentialsStore.read(c).password.equals(PASS));ok(CredentialsStore.load(c)!=null);}else if(phase.equals("clear")){CredentialsStore.clear(c);ok(!CredentialsStore.hasProfile(c));ok(CredentialsStore.read(c)==null);}result.putString("stream","PASS "+phase+" "+checks+" checks\n");finish(0,result);}catch(Throwable e){result.putString("stream","FAIL "+e+"\n");finish(1,result);}}
}
