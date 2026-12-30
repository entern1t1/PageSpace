package com.xz1.reader;
import org.json.*;
import java.io.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class Book {
 String id,title,author="",categoryCountry="",categoryAuthor="",remote="",file="",cover="",format;
 String collection=""; int locations=0,progressSpan=1; long progressAt=0; JSONArray marks=new JSONArray();
 boolean autoCache=false,pending=false,manualTitle=false,manualAuthor=false,movePending=false,renamePending=false; int chapter=0,scroll=0,readerPage=-1,readerPages=0; long seconds=0,last=0; JSONObject days=new JSONObject(); JSONArray sessions=new JSONArray();
 Book(String id,String title,String format){this.id=id;this.title=title;this.format=format;}
 boolean offline(){return !file.isEmpty()&&new File(file).isFile()&&new File(file).length()>0;}
 JSONObject json() throws JSONException {
  return new JSONObject().put("id",id).put("title",title).put("author",author).put("categoryCountry",categoryCountry).put("categoryAuthor",categoryAuthor).put("remote",remote).put("file",file).put("cover",cover).put("format",format).put("autoCache",autoCache).put("pending",pending).put("manualTitle",manualTitle).put("manualAuthor",manualAuthor).put("movePending",movePending).put("renamePending",renamePending).put("chapter",chapter).put("scroll",scroll).put("readerPage",readerPage).put("readerPages",readerPages).put("seconds",seconds).put("last",last).put("days",days).put("sessions",sessions).put("collection",collection).put("locations",locations).put("progressSpan",progressSpan).put("progressAt",progressAt).put("marks",marks);
 }
 static Book parse(JSONObject o)throws JSONException{
  Book b=new Book(o.getString("id"),o.getString("title"),o.getString("format")); b.author=o.optString("author");b.categoryCountry=o.optString("categoryCountry");b.categoryAuthor=o.optString("categoryAuthor");b.remote=o.optString("remote");b.file=o.optString("file");b.cover=o.optString("cover");b.autoCache=o.optBoolean("autoCache",false);b.pending=o.optBoolean("pending");b.manualTitle=o.optBoolean("manualTitle");b.manualAuthor=o.optBoolean("manualAuthor");b.movePending=o.optBoolean("movePending");b.renamePending=o.optBoolean("renamePending");b.chapter=o.optInt("chapter");b.scroll=o.optInt("scroll");b.readerPage=o.optInt("readerPage",-1);b.readerPages=o.optInt("readerPages",0);b.seconds=o.optLong("seconds");b.last=o.optLong("last");JSONObject d=o.optJSONObject("days");if(d!=null)b.days=d;JSONArray spans=o.optJSONArray("sessions");if(spans!=null)b.sessions=spans;b.collection=o.optString("collection");b.locations=Math.max(0,o.optInt("locations",0));b.progressSpan=o.optInt("progressSpan",1)==2?2:1;b.progressAt=Math.max(0,o.optLong("progressAt",0));JSONArray marks=o.optJSONArray("marks");if(marks!=null)b.marks=marks;return b;
 }
 int percent(){return ReaderMath.percent(chapter,locations,readerPage,readerPages,format.equals("pdf"),progressSpan);}
 static String hash(String s){try{byte[] d=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder a=new StringBuilder();for(byte x:d)a.append(String.format(Locale.ROOT,"%02x",x&255));return a.toString();}catch(Exception e){throw new IllegalStateException(e);}}
}
