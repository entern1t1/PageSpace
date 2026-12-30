package com.xz1.reader;
import android.content.*;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
final class Store {
 final Context ctx; final File root; final AtomicFile catalog; final ArrayList<Book> books=new ArrayList<>();
 Store(Context c)throws Exception{ctx=c;root=new File(c.getFilesDir(),"reader");if(!root.isDirectory()&&!root.mkdirs())throw new IOException("无法创建书库");catalog=new AtomicFile(new File(root,"catalog.json"));
  try(FileInputStream in=catalog.openRead()){JSONArray a=new JSONArray(new String(read(in,16*1024*1024),StandardCharsets.UTF_8));for(int i=0;i<a.length();i++)books.add(Book.parse(a.getJSONObject(i)));}catch(FileNotFoundException e){}
 }
 synchronized void save()throws Exception{JSONArray a=new JSONArray();for(Book b:books)a.put(b.json());byte[] bytes=a.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>16*1024*1024)throw new IOException("书架数据达到大小上限");FileOutputStream out=catalog.startWrite();try{out.write(bytes);catalog.finishWrite(out);}catch(Exception e){catalog.failWrite(out);throw e;}}
 Book find(String id){for(Book b:books)if(b.id.equals(id))return b;return null;}
 Book remote(String u){for(Book b:books)if(b.remote.equals(u))return b;return null;}
 File bookFile(Book b){return new File(root,b.id+"."+b.format);}
 File extracted(Book b){return new File(root,b.id+"-epub");}
 static byte[] read(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();copy(in,out,max);return out.toByteArray();}
 static long copy(InputStream in,OutputStream out,long max)throws IOException{byte[] buf=new byte[32768];long n=0;int k;while((k=in.read(buf))!=-1){n+=k;if(n>max)throw new IOException("文件超过大小限制");out.write(buf,0,k);}return n;}
 void cache(Book b,InputStream in)throws Exception{cache(b,in,-1);}
 void cache(Book b,InputStream in,long expected)throws Exception{File f=bookFile(b);OfflineCache.write(root,b.id,b.format,in,expected);b.file=f.getAbsolutePath();}
 boolean clearable(Book b){return OfflineCache.eligible(b.autoCache,b.offline(),!b.remote.isEmpty(),b.pending||b.movePending||b.renamePending);}
 long cacheSize(Book b){return OfflineCache.size(root,b.id,b.format);}
 void clearAutomatic(Book b)throws Exception{
  if(!clearable(b))return;
  OfflineCache.clear(root,b.id,b.format,b.file);
  b.file="";b.cover="";b.autoCache=false;save();
 }
 void metadata(Book b){if(!b.format.equals("epub")||!b.offline())return;try{Epub e=new Epub(this,b);if(!b.manualTitle&&!e.title.isEmpty())b.title=e.title;if(!b.manualAuthor)b.author=e.author;if(e.cover!=null)b.cover=e.cover.getAbsolutePath();}catch(Exception ignored){}}
}
