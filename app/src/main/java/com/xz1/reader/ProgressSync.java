package com.xz1.reader;
import android.content.*;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.json.*;
import okhttp3.*;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
/** One bounded progress-only file per installation. Never sends quotes, titles, credentials, or statistics. */
final class ProgressSync {
 static final String DIR=".pagespace-progress";
 static final int LIMIT=2*1024*1024;
 static boolean enabled(Context c){return c.getSharedPreferences("reading",0).getBoolean("progressSync",false);}
 static String device(Context c){SharedPreferences p=c.getSharedPreferences("reading",0);String id=p.getString("progressDevice","");if(!id.matches("[a-f0-9]{32}")){id=UUID.randomUUID().toString().replace("-","");p.edit().putString("progressDevice",id).commit();}return id;}
 static String key(Dav d,Book b){try{HttpUrl url=HttpUrl.get(b.remote);if(!d.safe(url)||url.encodedPath().endsWith("/"))return "";List<String> path=Dav.parts(url),root=Dav.parts(d.root);if(path.size()<=root.size()||Dav.format(path.get(path.size()-1))==null)return "";return Book.hash(String.join("/",path.subList(root.size(),path.size())));}catch(Exception e){return "";}}
 static long timestamp(Book b){return b.progressAt>0?b.progressAt:b.last;}
 static JSONObject location(Book b)throws JSONException{return new JSONObject().put("updated",timestamp(b)).put("chapter",b.chapter).put("page",b.readerPage).put("pages",b.readerPages).put("chapters",b.locations).put("span",b.progressSpan).put("scroll",b.scroll);}
 static boolean merge(Book b,JSONObject p){
  long t=p.optLong("updated",-1);int chapter=p.optInt("chapter",-1),page=p.optInt("page",-2),pages=p.optInt("pages",-1),chapters=p.optInt("chapters",-1),scroll=p.optInt("scroll",-1);
  if(t<=timestamp(b)||t>System.currentTimeMillis()+7L*86400000||chapter<0||chapter>=100000||page< -1||page>=100000||pages<0||pages>=100000||chapters<0||chapters>=100000||scroll<0||scroll>10000000)return false;
  if(chapters>0&&chapter>=chapters||pages>0&&page>=pages)return false;
  b.progressAt=t;b.progressSpan=p.optInt("span",1)==2?2:1;b.chapter=chapter;b.readerPage=page;b.readerPages=pages;b.locations=chapters;b.scroll=scroll;return true;
 }
 static HttpUrl folder(Dav d){return d.root.newBuilder().addPathSegment(DIR).addPathSegment("").build();}
 static List<HttpUrl> files(Dav d,HttpUrl dir)throws Exception{
  List<HttpUrl> files=new ArrayList<>();String xml="<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/></d:prop></d:propfind>";
  try(Response r=d.http.newCall(d.req(dir).header("Depth","1").method("PROPFIND",RequestBody.create(xml,MediaType.get("application/xml"))).build()).execute()){
   if(r.code()==404)return files;Dav.check(r);if(r.body()==null)throw new IOException("读取阅读进度目录失败");byte[] bytes=Store.read(r.body().byteStream(),LIMIT);XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);p.setInput(new ByteArrayInputStream(bytes),null);
   for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next())if(e==XmlPullParser.START_TAG&&"DAV:".equals(p.getNamespace())&&p.getName().equals("href")){HttpUrl u=dir.resolve(p.nextText().trim());if(u==null||!d.safe(u))continue;List<String> a=Dav.parts(dir),b=Dav.parts(u);if(b.size()==a.size()+1&&b.subList(0,a.size()).equals(a)&&!u.encodedPath().endsWith("/")&&b.get(b.size()-1).matches("progress-[a-f0-9]{32}\\.json")){if(files.size()>=64)throw new IOException("阅读进度设备数量超过上限");if(!files.contains(u))files.add(u);}}
  }return files;
 }
 static int synchronize(Context c,Dav d,Store store)throws Exception{
  if(!enabled(c))return 0;HttpUrl dir=folder(d);if(!d.safe(dir))throw new IOException("阅读进度目录无效");
  try(Response r=d.http.newCall(d.req(dir).method("MKCOL",null).build()).execute()){int code=r.code();if(code!=201&&code!=200&&code!=204&&code!=405&&code!=409)Dav.check(r);}
  String id=device(c);HttpUrl own=dir.newBuilder().addPathSegment("progress-"+id+".json").build();Map<String,Book> books=new HashMap<>();
  for(Book b:store.books){String k=key(d,b);if(!k.isEmpty())books.put(k,b);}
  int changed=0;for(HttpUrl f:files(d,dir)){
   try(Response r=d.http.newCall(d.req(f).get().build()).execute()){if(r.code()==404)continue;Dav.check(r);if(r.body()==null)continue;JSONObject data=new JSONObject(new String(Store.read(r.body().byteStream(),LIMIT),StandardCharsets.UTF_8));if(data.optInt("schema")!=1)continue;JSONObject items=data.optJSONObject("positions");if(items==null)continue;Iterator<String> iter=items.keys();while(iter.hasNext()){String k=iter.next();Book b=books.get(k);JSONObject p=items.optJSONObject(k);if(b!=null&&p!=null&&merge(b,p))changed++;}}
  }
  if(changed>0)store.save();books.clear();for(Book latest:new Store(c).books){String k=key(d,latest);if(!k.isEmpty())books.put(k,latest);}JSONObject positions=new JSONObject();for(Map.Entry<String,Book> entry:books.entrySet())if(timestamp(entry.getValue())>0)positions.put(entry.getKey(),location(entry.getValue()));JSONObject out=new JSONObject().put("schema",1).put("positions",positions);byte[] bytes=out.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>LIMIT)throw new IOException("阅读进度文件超过上限");
  if(positions.length()>0)try(Response r=d.http.newCall(d.req(own).put(RequestBody.create(bytes,MediaType.get("application/json"))).build()).execute()){Dav.check(r);}return changed;
 }
}
