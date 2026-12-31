package com.xz1.reader;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.widget.ImageView;
import android.util.LruCache;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.util.zip.*;
import okhttp3.*;
final class Jackets {
 final MainActivity a;
 final ExecutorService pool=Executors.newFixedThreadPool(2);
 final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(10*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 final Set<String> failed=Collections.synchronizedSet(new HashSet<>());
 final Object[] locks={new Object(),new Object(),new Object(),new Object()};
 Jackets(MainActivity a){this.a=a;}
 void bind(ImageView v,Book b){
  String id=b.id;v.setTag(id);v.setImageBitmap(null);
  Bitmap prior=cache.get(id);if(prior!=null){v.setImageBitmap(prior);return;}
  v.post(()->{if(!v.isAttachedToWindow()||pool.isShutdown()||!id.equals(v.getTag()))return;
   Dav dav=a.dav;Store store=a.store;boolean local=b.offline();String file=b.file,remote=b.remote,cover=b.cover;
   boolean allow=dav!=null&&!a.needSync&&!a.syncFailed&&a.syncWork==null&&a.bookWork==null&&a.foreground&&a.online()&&!a.connectivity.isActiveNetworkMetered()&&a.getPreferences(0).getBoolean("jackets",true);
   pool.execute(()->{if(Thread.currentThread().isInterrupted())return;
    synchronized(locks[id.hashCode()&3]){
     Bitmap pic=cache.get(id);File dest=new File(store.root,id+".front.jpg");
     String key=id+(local?"L":"R");
     if(pic==null&&dest.isFile())pic=BitmapFactory.decodeFile(dest.getPath());
     if(pic==null&&!failed.contains(key)){
      File tmp=null;
      try{
       if(local&&!cover.isEmpty()&&new File(cover).isFile())try(InputStream in=new FileInputStream(cover)){pic=decode(in);}
       if(pic==null){
        File src=new File(file);
        if(!local){

         if(!allow||remote.isEmpty())return;
         tmp=File.createTempFile("jacket",".tmp",a.getCacheDir());src=tmp;
         try(Response r=dav.http.newCall(dav.req(HttpUrl.get(remote)).get().build()).execute()){
          Dav.check(r);if(r.body()==null||r.body().contentLength()>16000000)throw new IOException();
          try(OutputStream out=new FileOutputStream(tmp)){Store.copy(r.body().byteStream(),out,16000000);}
         }
        }
        pic=b.format.equals("pdf")?pdf(src):epub(src);
       }
       if(pic!=null){
        File part=File.createTempFile("front",".tmp",store.root);
        try{try(OutputStream out=new FileOutputStream(part)){if(!pic.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException();}part.renameTo(dest);}finally{part.delete();}
       }
      }catch(Exception ignored){}finally{if(tmp!=null)tmp.delete();}
      if(pic==null)failed.add(key);
     }
     if(pic!=null){cache.put(id,pic);Bitmap result=pic;v.post(()->{if(id.equals(v.getTag()))v.setImageBitmap(result);});}
    }
   });
  });
 }
 static Bitmap pdf(File f)throws Exception{
  try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd);PdfRenderer.Page page=pdf.openPage(0)){
   float scale=Math.min(440f/page.getWidth(),660f/page.getHeight());
   Bitmap out=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
   out.eraseColor(Color.WHITE);page.render(out,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);return out;
  }
 }
 static Bitmap decode(InputStream in)throws IOException{
  byte[] bytes=Store.read(in,12*1024*1024);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
  if(o.outWidth<60||o.outHeight<80)return null;
  o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>920)o.inSampleSize*=2;
  o.inJustDecodeBounds=false;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
 }
 static Bitmap epub(File f)throws Exception{
  try(ZipFile z=new ZipFile(f)){
   List<ZipEntry> images=new ArrayList<>();StringBuilder hints=new StringBuilder();Enumeration<? extends ZipEntry> entries=z.entries();
   int n=0;while(entries.hasMoreElements()&&n++<30000){
    ZipEntry e=entries.nextElement();String name=e.getName().toLowerCase(Locale.ROOT);
    if(name.matches(".*[.](jpg|jpeg|webp|png|gif|bmp)")&&e.getSize()<=12000000)images.add(e);
    if((name.endsWith(".opf")||name.matches(".*(cover|front|titlepage|封面).*?[.](xhtml|html|svg)"))&&e.getSize()<1000000&&hints.length()<2000000)
     try(InputStream in=z.getInputStream(e)){hints.append(new String(Store.read(in,1000000),java.nio.charset.StandardCharsets.UTF_8));}
   }
   String hint=android.net.Uri.decode(hints.toString()).toLowerCase(Locale.ROOT);
   Map<ZipEntry,Integer> scores=new HashMap<>();
   for(ZipEntry e:images)scores.put(e,CoverRank.score(e.getName(),hint));
   images.sort((x,y)->Integer.compare(scores.get(y),scores.get(x)));
   int tries=0;for(ZipEntry e:images){if(tries++>=10)break;try(InputStream in=z.getInputStream(e)){Bitmap b=decode(in);if(b!=null&&(scores.get(e)>0||b.getHeight()>=b.getWidth()&&b.getWidth()>=180))return b;}catch(IOException ignored){}}
   return null;
  }
 }
}
