package com.xz1.reader;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;
import okhttp3.*;
import org.json.*;

/** Signed app integration on a disposable emulator. All DAV responses are injected in memory. */
final class OfflineFirstFixture {
 static final String ROOT="https://offline-fixture.invalid/books/",USER="fixture-only",PASS="not-real-credentials";
 final Instrumentation test; final Context context; final Fake fake=new Fake();
 Dav account; volatile MainActivity main; int checks; String stage="seed";
 static final String LOCAL=Book.hash("offline-test-local"),CACHED=Book.hash("offline-test-cached"),REMOTE=Book.hash(ROOT+"Remote.epub"),NEW=Book.hash(ROOT+"New.epub");
 static final byte[] EPUB=epub();
 OfflineFirstFixture(Instrumentation i){test=i;context=i.getTargetContext();}
 static void entry(ZipOutputStream z,String name,String contents)throws IOException{z.putNextEntry(new ZipEntry(name));z.write(contents.getBytes(StandardCharsets.UTF_8));z.closeEntry();}
 static byte[] epub(){try{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(bytes)){
   entry(z,"mimetype","application/epub+zip");
   entry(z,"META-INF/container.xml","<container xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile full-path='OPS/book.opf' media-type='application/oebps-package+xml'/></rootfiles></container>");
   entry(z,"OPS/book.opf","<package xmlns='http://www.idpf.org/2007/opf' version='3.0' unique-identifier='id'><metadata xmlns:dc='http://purl.org/dc/elements/1.1/'><dc:identifier id='id'>offline-test</dc:identifier><dc:title>合成书</dc:title><dc:creator>测试作者</dc:creator></metadata><manifest><item id='a' href='a.xhtml' media-type='application/xhtml+xml'/><item id='b' href='b.xhtml' media-type='application/xhtml+xml'/><item id='nav' href='nav.xhtml' properties='nav' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='a'/><itemref idref='b'/></spine></package>");
   for(String k:new String[]{"a","b"}){StringBuilder body=new StringBuilder("<html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'><head><title>测试章节</title></head><body><h1>测试章节</h1><p>脚注 <a epub:type='noteref' href='#note'>本页注释</a></p><aside id='note' epub:type='footnote'>合成注释内容</aside>");for(int n=0;n<80;n++)body.append("<p>这是用于测试阅读进度和离线书架的合成段落，检查翻页时保持完整章节。").append(n).append("</p>");entry(z,"OPS/"+k+".xhtml",body.append("</body></html>").toString());}
   entry(z,"OPS/nav.xhtml","<html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'><body><nav epub:type='toc'><ol><li><a href='a.xhtml'>第一章</a></li><li><a href='b.xhtml'>第二章</a></li></ol></nav></body></html>");
  }return bytes.toByteArray();}catch(IOException e){throw new AssertionError(e);}}
 static final class Fake implements Interceptor{
  volatile int mode=0;volatile int scans=0,gets=0;volatile CountDownLatch scanEntered=new CountDownLatch(1),scanGate=new CountDownLatch(1),getEntered=new CountDownLatch(1),getGate=new CountDownLatch(1);
  String item(String path){return "<d:response><d:href>"+path+"</d:href><d:propstat><d:prop><d:resourcetype/></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>";}
  void pause(Chain c,CountDownLatch latch)throws IOException{try{long deadline=SystemClock.elapsedRealtime()+25000;while(!latch.await(80,TimeUnit.MILLISECONDS)){if(c.call().isCanceled())throw new IOException("canceled fixture");if(SystemClock.elapsedRealtime()>deadline)throw new IOException("fixture wait exceeded");}}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("interrupted");}}
  public Response intercept(Chain c)throws IOException{
   Request r=c.request();if(!r.url().host().equals("offline-fixture.invalid"))throw new AssertionError("unexpected network destination");
   int code=200;String type="application/xml";byte[] body=new byte[0];
   if(r.method().equals("PROPFIND")){scans++;scanEntered.countDown();if(mode==0)pause(c,scanGate);if(mode==1)code=401;else if(mode==2)throw new IOException("synthetic offline");else{code=207;body=("<d:multistatus xmlns:d='DAV:'>"+item("/books/Cached.epub")+item("/books/Remote.epub")+item("/books/New.epub")+"</d:multistatus>").getBytes(StandardCharsets.UTF_8);}}
   else if(r.method().equals("GET")){gets++;getEntered.countDown();pause(c,getGate);type="application/epub+zip";body=EPUB;}
   else throw new AssertionError("unexpected "+r.method());
   return new Response.Builder().request(r).protocol(Protocol.HTTP_1_1).code(code).message("synthetic").body(ResponseBody.create(body,MediaType.get(type))).build();
  }
 }
 void ok(boolean yes,String detail){if(!yes)throw new AssertionError(stage+" check "+(checks+1)+": "+detail);checks++;}
 void waitFor(BooleanSupplier cond,String message)throws Exception{long end=SystemClock.elapsedRealtime()+12000;while(SystemClock.elapsedRealtime()<end){test.waitForIdleSync();if(cond.getAsBoolean())return;SystemClock.sleep(60);}throw new IOException(stage+" timeout "+message);}
 void tap(String name)throws Exception{
  for(int i=0;i<65;i++){AccessibilityNodeInfo root=test.getUiAutomation().getRootInActiveWindow();if(root!=null&&click(root,name)){SystemClock.sleep(150);return;}SystemClock.sleep(75);}
  throw new IOException(stage+" no UI click "+name);
 }
 boolean click(AccessibilityNodeInfo node,String name){
  CharSequence text=node.getText(),desc=node.getContentDescription();
  if((text!=null&&text.toString().equals(name))||(desc!=null&&desc.toString().equals(name))){AccessibilityNodeInfo x=node;while(x!=null){if(x.isClickable()&&x.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;x=x.getParent();}}
  for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo ch=node.getChild(i);if(ch!=null&&click(ch,name))return true;}return false;
 }
 void shot(String name)throws Exception{Bitmap b=test.getUiAutomation().takeScreenshot();if(b==null)return;File dir=new File(context.getFilesDir(),"synthetic-screens");dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();}
 Book fresh(String id)throws Exception{return new Store(context).find(id);}
 void seed()throws Exception{
  Store store=new Store(context);ok(store.books.isEmpty(),"fixture requires fresh synthetic catalog");
  Book local=new Book(LOCAL,"本地测试书","epub");local.author="测试作者";local.manualTitle=true;store.cache(local,new ByteArrayInputStream(EPUB));store.books.add(local);
  Book cached=new Book(CACHED,"云端已缓存","epub");cached.author="测试作者";cached.manualTitle=true;cached.remote=ROOT+"Cached.epub";cached.autoCache=true;store.cache(cached,new ByteArrayInputStream(EPUB));store.books.add(cached);
  Book remote=new Book(REMOTE,"云端待下载","epub");remote.author="测试作者";remote.manualTitle=true;remote.remote=ROOT+"Remote.epub";store.books.add(remote);
  store.save();CredentialsStore.save(context,ROOT,USER,PASS);context.getSharedPreferences("reading",0).edit().putBoolean("progressSync",false).commit();
 }
 void beforeResume(Activity a){if(a instanceof MainActivity&&main!=a){main=(MainActivity)a;main.dav=account;main.needSync=true;main.getPreferences(0).edit().putBoolean("jackets",false).commit();}}
 ReaderActivity open(String label)throws Exception{
  Instrumentation.ActivityMonitor monitor=test.addMonitor(ReaderActivity.class.getName(),null,false);tap(label);
  ReaderActivity r=(ReaderActivity)test.waitForMonitorWithTimeout(monitor,3500);test.removeMonitor(monitor);ok(r!=null,"local click must open within 3.5s while cloud is blocked");
  waitFor(()->r.ready&&!r.loading,"reader ready");return r;
 }
 void turn(ReaderActivity r)throws Exception{int n=r.screen;test.runOnMainSync(()->r.showControls(true));tap("下一页");waitFor(()->r.screen>n,"next page");test.runOnMainSync(r::save);ok(r.screen>n,"real page changed");}
 void back(ReaderActivity r)throws Exception{test.runOnMainSync(r::finish);waitFor(()->main.foreground&&!main.returning,"return shelf");}
 String run()throws Exception{
  try{seed();account=new Dav(ROOT,USER,PASS,new OkHttpClient.Builder().addInterceptor(fake).build());
   stage="startup";test.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));ok(fake.scanEntered.await(4,TimeUnit.SECONDS),"onResume automatically started scan");waitFor(()->main!=null&&main.foreground&&main.syncWork!=null,"active scan");ok(main.syncWork!=null&&!main.busy,"sync independent of global busy "+main.busy+" foreground="+main.foreground+" destroyed="+main.isDestroyed());test.runOnMainSync(()->main.switchTab(1));shot("offline-first-sync-shelf");
   stage="local while scanning";ReaderActivity local=open("本地测试书 测试作者 可离线");ok(local.book.id.equals(LOCAL)&&fake.scanGate.getCount()==1,"local truly opened before scan release");turn(local);back(local);ok(fresh(LOCAL).readerPage>=1,"local position persisted");
   stage="cached while scanning";ReaderActivity cached=open("云端已缓存 测试作者 可离线");ok(cached.book.id.equals(CACHED)&&fake.scanGate.getCount()==1,"cached opened before scan release");turn(cached);
   int before=cached.screen;fake.scanGate.countDown();waitFor(()->main.syncWork==null,"scan completion");ok(fresh(NEW)!=null,"discovered cloud book persisted while reading");turn(cached);ok(fresh(CACHED).readerPage>before,"reader persisted after scan completion");ok(fresh(NEW)!=null,"reader did not clobber new book");
   back(cached);ok(main.store.find(NEW)!=null,"shelf refresh after reader exit");ok(fake.gets==0,"no cloud book downloaded to open local/cached");
   stage="single download cancellation";tap("云端待下载 测试作者 云端");ok(fake.getEntered.await(4,TimeUnit.SECONDS),"independent GET started");ok(main.bookWork!=null&&!main.busy,"download does not block shelf");
   test.runOnMainSync(()->main.status.performClick());waitFor(()->main.bookWork==null,"cancel");ok(!fresh(REMOTE).offline(),"cancelled download uncommitted");
   stage="download while reading another";fake.getEntered=new CountDownLatch(1);fake.getGate=new CountDownLatch(1);tap("云端待下载 测试作者 云端");ok(fake.getEntered.await(4,TimeUnit.SECONDS),"retry GET started");ReaderActivity during=open("本地测试书 测试作者 可离线");fake.getGate.countDown();waitFor(()->main.bookWork==null,"background download complete");ok(fresh(REMOTE).offline(),"complete cache durable");ok(during.foregroundReading,"stale download callback did not replace another open book");ok(Arrays.equals(EPUB,Store.read(new FileInputStream(fresh(REMOTE).file),1024*1024)),"download exact file");
   back(during);ReaderActivity downloaded=open("云端待下载 测试作者 可离线");ok(downloaded.book.id.equals(REMOTE),"downloaded cache opens");back(downloaded);
   stage="auth failure";fake.mode=1;String cipher=context.getSharedPreferences("dav",0).getString("cipher","");test.runOnMainSync(()->main.sync(true));waitFor(()->main.syncWork==null,"401 handled");ok(main.syncFailed,"auth failed status");ok(CredentialsStore.hasProfile(context)&&context.getSharedPreferences("dav",0).getString("cipher","").equals(cipher),"credentials preserved");ok(fresh(LOCAL).offline()&&fresh(CACHED).offline(),"local files preserved");local=open("本地测试书 测试作者 可离线");back(local);
   stage="offline network error";fake.mode=2;test.runOnMainSync(()->main.sync(true));waitFor(()->main.syncWork==null,"offline handled");ok(main.syncFailed&&fresh(REMOTE).offline(),"network failure retained downloaded copy");cached=open("云端已缓存 测试作者 可离线");back(cached);
   stage="catalog merge";Store staleReader=new Store(context),staleCloud=new Store(context);Book rb=staleReader.find(CACHED),cb=staleCloud.find(CACHED);int page=rb.readerPage+1;rb.readerPage=page;rb.progressAt=System.currentTimeMillis()+100;rb.seconds+=11;rb.marks=new JSONArray().put(new JSONObject().put("id","synthetic-mark"));staleReader.save();cb.remote=ROOT+"Moved.epub";cb.pending=false;cb.readerPage=0;cb.progressAt=1;staleCloud.save();
   Book latest=fresh(CACHED);ok(latest.readerPage==page&&latest.seconds==rb.seconds&&latest.marks.length()==1&&latest.remote.equals(ROOT+"Moved.epub"),"stale cloud snapshot preserved newer position/marks while remote changed");
   rb.readerPage=page+1;rb.progressAt+=100;staleReader.save();latest=fresh(CACHED);ok(latest.readerPage==page+1&&latest.remote.endsWith("Moved.epub"),"stale reader preserved changed cloud remote");
   Store stale=new Store(context),manage=new Store(context);manage.books.remove(manage.find(NEW));manage.save();stale.find(NEW).last=120;stale.save();ok(fresh(NEW)==null,"deleted book not resurrected by stale snapshot");
   ok(fresh(LOCAL).offline()&&fresh(CACHED).offline()&&fresh(REMOTE).offline(),"all complete caches intact");
   return "PASS "+checks+" offline-first cloud/catalog checks\n";
  }finally{fake.scanGate.countDown();fake.getGate.countDown();if(main!=null)test.runOnMainSync(main::finish);}
 }
}
