package com.xz1.reader;
import okhttp3.*;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
final class Dav {
 final HttpUrl root; final String auth; final Map<HttpUrl,List<Item>> directoryCache=new HashMap<>(); final OkHttpClient http;
 static OkHttpClient defaultHttp(){return new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(20,TimeUnit.SECONDS).readTimeout(90,TimeUnit.SECONDS).writeTimeout(180,TimeUnit.SECONDS).build();}
 Dav(String address,String user,String pass){this(address,user,pass,defaultHttp());}
 Dav(String address,String user,String pass,OkHttpClient http){this.http=http;HttpUrl u=HttpUrl.get(address.trim());if(!u.isHttps()||!u.username().isEmpty()||!u.password().isEmpty()||u.query()!=null||u.fragment()!=null)throw new IllegalArgumentException("请输入 HTTPS WebDAV 文件夹地址");root=u.encodedPath().endsWith("/")?u:u.newBuilder().addPathSegment("").build();auth=Credentials.basic(user,pass,StandardCharsets.UTF_8);}
 private Dav(Dav original){root=original.root;auth=original.auth;http=original.http.newBuilder().dispatcher(new Dispatcher()).build();}
 // Independent request/cancellation scope and folder cache; credentials remain in memory.
 Dav fork(){return new Dav(this);}
 static List<String> parts(HttpUrl u){ArrayList<String> p=new ArrayList<>(u.pathSegments());while(!p.isEmpty()&&p.get(p.size()-1).isEmpty())p.remove(p.size()-1);return p;}
 boolean safe(HttpUrl u){if(u==null||!u.isHttps()||!u.host().equals(root.host())||u.port()!=root.port()||!u.username().isEmpty()||!u.password().isEmpty()||u.query()!=null||u.fragment()!=null)return false;List<String> p=parts(u),r=parts(root);if(p.size()<r.size()||!p.subList(0,r.size()).equals(r))return false;for(String s:p)if(s.isEmpty()||s.equals(".")||s.equals("..")||s.contains("/")||s.contains("\\"))return false;return true;}
 Request.Builder req(HttpUrl url){if(!safe(url))throw new IllegalArgumentException("WebDAV 路径无效");return new Request.Builder().url(url).header("Authorization",auth);}
 static void check(Response r)throws IOException{if(!r.isSuccessful())throw new IOException("WebDAV HTTP "+r.code());}
 static class Item{HttpUrl url;boolean folder;String name;Item(HttpUrl u,boolean f,String n){url=u;folder=f;name=n;}}
 List<Item> list(HttpUrl dir)throws Exception{
  String xml="<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/></d:prop></d:propfind>";
  Request req=req(dir).header("Depth","1").method("PROPFIND",RequestBody.create(xml,MediaType.get("application/xml"))).build();
  try(Response r=http.newCall(req).execute()){check(r);if(r.body()==null)throw new IOException("空响应");XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(r.body().byteStream(),null);List<Item> out=new ArrayList<>();String href=null;boolean collection=false,in=false,type=false;
   for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next()){
    if(e==XmlPullParser.START_TAG&&"DAV:".equals(p.getNamespace())){switch(p.getName()){case "response":in=true;href=null;collection=false;type=false;break;case "href":if(in&&href==null)href=p.nextText();break;case "resourcetype":if(in)type=true;break;case "collection":if(in)collection=true;break;}}
    else if(e==XmlPullParser.END_TAG&&"DAV:".equals(p.getNamespace())&&p.getName().equals("response")){in=false;if(href==null)continue;HttpUrl u=dir.resolve(href.trim());if(!safe(u))continue;List<String> fp=parts(dir),up=parts(u);if(up.size()!=fp.size()+1||!up.subList(0,fp.size()).equals(fp))continue;collection|=u.encodedPath().endsWith("/");if(collection&&!u.encodedPath().endsWith("/"))u=u.newBuilder().addPathSegment("").build();String name=up.get(up.size()-1);if(collection||type&&format(name)!=null){out.add(new Item(u,collection,name));if(out.size()>20000)throw new IOException("目录过大，请缩小范围");}}
   }return out;
  }
 }
 List<Item> scan()throws Exception{directoryCache.clear();List<Item> result=new ArrayList<>();ArrayDeque<HttpUrl> queue=new ArrayDeque<>();Set<HttpUrl> visited=new HashSet<>();queue.add(root);while(!queue.isEmpty()){HttpUrl u=queue.remove();if(!visited.add(u))continue;if(visited.size()>1000||result.size()>20000)throw new IOException("目录太大，缩小 WebDAV 书库范围");List<Item> rows=list(u);directoryCache.put(u,rows);for(Item i:rows){if(i.folder){if(!i.name.equals(ProgressSync.DIR))queue.add(i.url);}else result.add(i);}}return result;}
 static String format(String n){String s=n.toLowerCase(Locale.ROOT);if(s.endsWith(".epub"))return "epub";if(s.endsWith(".pdf"))return "pdf";return null;}
 void download(Book b,Store store)throws Exception{HttpUrl u=HttpUrl.get(b.remote);try(Response r=http.newCall(req(u).get().build()).execute()){check(r);if(r.body()==null)throw new IOException("空文件");try(InputStream i=r.body().byteStream()){store.cache(b,i,r.body().contentLength());}}}
 void deleteBook(Book b)throws Exception{
  if(b.remote==null||b.remote.isEmpty())throw new IOException("没有云端副本");
  HttpUrl u=HttpUrl.get(b.remote);List<String> path=parts(u),base=parts(root);
  if(!safe(u)||path.size()<=base.size()||u.encodedPath().endsWith("/")||!b.format.equals(format(path.get(path.size()-1))))throw new IOException("只允许删除书库内的单个 EPUB 或 PDF 文件");
  Request request=req(u).delete().build();
  try(Response r=http.newCall(request).execute()){
   if(r.code()==404||r.code()==200||r.code()==204)return;
   if(r.code()==202||r.code()==207)throw new IOException("云端删除尚未确认，已保留本地书籍");
   check(r);throw new IOException("云端删除未确认：HTTP "+r.code());
  }
 } static String groupName(String name,String fallback){return BookMetadata.segment(name,fallback);}
 static void suggestCategory(Book b){suggestCategory(b,b.title+"."+b.format);}
 static void suggestCategory(Book b,String filename){
  if(!b.categoryCountry.isEmpty()&&!b.categoryAuthor.isEmpty())return;
  BookMetadata.Result result=BookMetadata.inspect(new File(b.file),filename);
  if(b.categoryAuthor.isEmpty())b.categoryAuthor=result.author;if(b.categoryCountry.isEmpty())b.categoryCountry=result.country;
 } List<Item> cachedFolders(HttpUrl parent)throws Exception{List<Item> rows=directoryCache.get(parent);if(rows==null){rows=list(parent);directoryCache.put(parent,rows);}return rows;}
 Item matchingFolder(HttpUrl parent,String name,boolean country)throws Exception{for(Item item:cachedFolders(parent))if(item.folder&&(country?BookMetadata.sameCountry(item.name,name):BookMetadata.sameAuthor(item.name,name)))return item;return null;}
 HttpUrl ensureFolder(HttpUrl parent,String label,boolean country)throws Exception{
  String name=groupName(label,country?"待分类":"未知作者");Item existing=matchingFolder(parent,name,country);if(existing!=null)return existing.url;
  HttpUrl target=parent.newBuilder().addPathSegment(name).addPathSegment("").build();if(!safe(target)||parts(target).size()!=parts(parent).size()+1)throw new IOException("分类目录无效");
  try(Response resp=http.newCall(req(target).method("MKCOL",null).build()).execute()){
   int status=resp.code();if(status!=201&&status!=200&&status!=204&&status!=405&&status!=409)check(resp);
   directoryCache.remove(parent);Item checked=matchingFolder(parent,name,country);if(checked==null)throw new IOException("没有确认分类目录创建成功（HTTP "+status+"）");return checked.url;
  }
 }
 HttpUrl createFolder(HttpUrl parent,String name)throws Exception{
  if(!safe(parent)||!parent.encodedPath().endsWith("/")||!BookMetadata.validSegment(name)||!name.equals(name.trim())||name.startsWith("."))throw new IOException("文件夹名称或路径无效");
  HttpUrl target=parent.newBuilder().addPathSegment(name).addPathSegment("").build();if(!safe(target)||parts(target).size()!=parts(parent).size()+1)throw new IOException("文件夹路径无效");
  for(Item item:list(parent))if(item.name.equals(name)){if(item.folder)return item.url;throw new IOException("同名文件已存在，未覆盖");}
  try(Response response=http.newCall(req(target).method("MKCOL",null).build()).execute()){int status=response.code();if(status!=201&&status!=200&&status!=204&&status!=405&&status!=409)check(response);directoryCache.remove(parent);for(Item item:list(parent))if(item.folder&&item.url.equals(target))return target;throw new IOException("无法确认文件夹创建成功（HTTP "+status+"）");}
 }
 HttpUrl groupFor(Book b)throws Exception{
  suggestCategory(b);String author=groupName(b.categoryAuthor,"未知作者"),country=groupName(BookMetadata.canonicalCountry(b.categoryCountry),"待分类");
  if(!author.equals("未知作者")&&country.equals("待分类")){
   HttpUrl found=null;for(Item c:cachedFolders(root)){if(!c.folder||c.name.equals("待分类"))continue;Item match=matchingFolder(c.url,author,false);if(match!=null){if(found!=null){found=null;break;}found=match.url;}}
   if(found!=null)return found;
  }
  return ensureFolder(ensureFolder(root,country,true),author,false);
 } String editedFilename(Book b){String title=b.title.replaceAll("[/\\\\:*?\"<>|\\p{Cntrl}]","_").trim();if(title.isEmpty())title="书籍";if(title.length()>100)title=title.substring(0,100);return title+"-"+b.id.substring(0,8)+"."+b.format;}
 void moveBook(Book b)throws Exception{
  if(!b.movePending)return;if(b.remote==null||b.remote.isEmpty())throw new IOException("待调整书籍没有云端地址");
  HttpUrl from=HttpUrl.get(b.remote);List<String> path=parts(from),base=parts(root);if(!safe(from)||path.size()<=base.size()||from.encodedPath().endsWith("/")||!b.format.equals(format(path.get(path.size()-1))))throw new IOException("无效云端书籍路径");
  HttpUrl folder=groupFor(b);String name=b.renamePending?editedFilename(b):path.get(path.size()-1);HttpUrl to=folder.newBuilder().addPathSegment(name).build();
  if(!safe(to)||parts(to).size()!=parts(folder).size()+1||to.encodedPath().endsWith("/"))throw new IOException("无效云端目标路径");
  if(from.equals(to)){b.movePending=false;b.renamePending=false;return;}
  Request request=req(from).header("Destination",to.toString()).header("Overwrite","F").method("MOVE",null).build();
  try(Response response=http.newCall(request).execute()){
   int result=response.code();if(result==412)throw new IOException("目标文件已存在，未覆盖任何书籍");
   if(result!=200&&result!=201&&result!=204){check(response);throw new IOException("未确认云端移动成功：HTTP "+result);}
   b.remote=to.toString();b.movePending=false;b.renamePending=false;
  }
 } void upload(Book b)throws Exception{File f=new File(b.file);if(!f.isFile())throw new IOException("本地书籍不存在");if(f.length()>100_000_000L)throw new IOException("WebDAV 上传限制 100 MB");String name=b.title.replaceAll("[/\\\\:*?\"<>|]","_").trim();if(name.isEmpty())name="书籍";if(name.length()>100)name=name.substring(0,100);HttpUrl dest=groupFor(b);HttpUrl u=dest.newBuilder().addPathSegment(name+"-"+b.id.substring(0,8)+"."+b.format).build();
  try(Response r=http.newCall(req(u).header("If-None-Match","*").put(RequestBody.create(f,MediaType.get("application/octet-stream"))).build()).execute()){check(r);b.remote=u.toString();b.pending=false;}
 }
}
