package com.xz1.reader;
import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;
import okhttp3.*;
/** Disposable emulator only. Intercepts all test requests locally with synthetic documents. */
public final class CloudFixture extends Instrumentation {
 int checks; MainActivity activity; Fake fake; Dav dav; static final String ROOT="https://fixture.invalid/books/";
 static byte[] pdf(){String marks="0.2 0.4 0.7 rg\n10 10 100 150 re f\n";String[] objects={"<< /Type /Catalog /Pages 2 0 R >>","<< /Type /Pages /Kids [3 0 R] /Count 1 >>","<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 300] /Contents 4 0 R /Resources << >> >>","<< /Length "+marks.length()+" >>\nstream\n"+marks+"endstream"};StringBuilder s=new StringBuilder("%PDF-1.4\n");int[] offsets=new int[4];for(int i=0;i<4;i++){offsets[i]=s.length();s.append(i+1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");}int x=s.length();s.append("xref\n0 5\n0000000000 65535 f \n");for(int off:offsets)s.append(String.format(Locale.ROOT,"%010d 00000 n \n",off));s.append("trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n").append(x).append("\n%%EOF\n");return s.toString().getBytes(StandardCharsets.US_ASCII);}
 static final byte[] PDF=pdf();
 static final class Fake implements Interceptor {
  boolean created=false,denyDelete=true,deleted=false; int get=0,put=0,remove=0,prop=0,mk=0; final List<String> paths=Collections.synchronizedList(new ArrayList<>());
  String entry(String path,boolean directory){return "<d:response><d:href>"+path+"</d:href><d:propstat><d:prop><d:resourcetype>"+(directory?"<d:collection/>":"")+"</d:resourcetype></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>";}
  @Override public Response intercept(Chain chain)throws IOException{Request r=chain.request();if(!r.url().host().equals("fixture.invalid")||!r.url().isHttps())throw new AssertionError("unexpected host");String path=r.url().encodedPath();paths.add(r.method()+" "+path);int code=207;String content="application/xml";byte[] data=new byte[0];switch(r.method()){
  case "PROPFIND":prop++;String list=entry(path,true);if(path.equals("/books/")){list+=entry("/books/France/",true)+entry("/books/Root.epub",false)+entry("/books/.pagespace-progress/",true)+entry("https://outside.invalid/books/Bad.pdf",false);if(created)list+=entry("/books/NewFolder/",true);}else if(path.equals("/books/France/")){list+=entry("/books/France/Camus/",true);}else if(path.equals("/books/France/Camus/")&&!deleted)list+=entry("/books/France/Camus/Sample.pdf",false);data=("<?xml version=\"1.0\"?><d:multistatus xmlns:d=\"DAV:\">"+list+"</d:multistatus>").getBytes(StandardCharsets.UTF_8);break;
  case "MKCOL":mk++;if(path.equals("/books/NewFolder/")){created=true;code=201;}else code=409;break;
  case "GET":get++;if(path.equals("/books/France/Camus/Sample.pdf")&&!deleted){data=PDF;content="application/pdf";code=200;}else code=404;break;
  case "DELETE":remove++;if(!path.equals("/books/France/Camus/Sample.pdf")||denyDelete)code=403;else {deleted=true;code=204;}break;
  default:code=405;
  }return new Response.Builder().request(r).protocol(Protocol.HTTP_1_1).code(code).message("fixture").body(ResponseBody.create(data,MediaType.get(content))).build();}
 }
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 void ok(boolean value){if(!value)throw new AssertionError("check "+(checks+1));checks++;}
 void waitFor(BooleanSupplier test)throws Exception{for(int i=0;i<100;i++){waitForIdleSync();if(test.getAsBoolean())return;SystemClock.sleep(120);}throw new IOException("timeout at check "+(checks+1));}
 void tap(String text)throws Exception{for(int i=0;i<50;i++){AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();if(root!=null){for(AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByText(text)){if(n.getText()!=null&&text.contentEquals(n.getText())){AccessibilityNodeInfo cur=n;while(cur!=null){if(cur.isClickable()&&cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)){SystemClock.sleep(200);return;}cur=cur.getParent();}}}}SystemClock.sleep(150);}throw new IOException("no UI action: "+text);}
 void shot(String name)throws Exception{Bitmap b=getUiAutomation().takeScreenshot();if(b==null)return;File dir=new File(activity.getFilesDir(),"synthetic-screens");dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();}
 @Override public void onStart(){Bundle out=new Bundle();try{Context ctx=getTargetContext();activity=(MainActivity)startActivitySync(new Intent(ctx,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();fake=new Fake();dav=new Dav(ROOT,"fixture","synthetic-only",new OkHttpClient.Builder().addInterceptor(fake).build());runOnMainSync(()->{activity.dav=dav;activity.needSync=false;activity.getPreferences(0).edit().putBoolean("jackets",false).commit();activity.switchTab(1);});ok(activity.online());
  // Enter using the actual shelf button; no additional connection UI.
  tap("云端书库");waitFor(()->!activity.busy&&activity.cloud.current!=null&&activity.cloud.current.equals(dav.root));ok(activity.cloud.rows.size()==2);ok(fake.prop==1);ok(CloudBrowser.filter(activity.cloud.rows,"root").size()==1);ok(CloudBrowser.parent(dav,dav.root).equals(dav.root));shot("merged-cloud-root");
  tap("France");waitFor(()->!activity.busy&&activity.cloud.current.encodedPath().equals("/books/France/"));ok(CloudBrowser.parent(dav,activity.cloud.current).equals(dav.root));tap("Camus");waitFor(()->!activity.busy&&activity.cloud.current.encodedPath().equals("/books/France/Camus/"));ok(fake.prop==3);ok(CloudBrowser.displayPath(dav,activity.cloud.current).equals("France / Camus"));shot("merged-cloud-folder");
  tap("Sample.pdf");waitFor(()->!activity.busy&&activity.store.books.size()==1);ok(activity.store.books.size()==1);Book book=activity.store.books.get(0);ok(book.categoryCountry.equals("France")&&book.categoryAuthor.equals("Camus"));String id=book.id;shot("merged-cloud-book-actions");tap("下载并离线保留");waitFor(()->!activity.busy&&book.offline());ok(Arrays.equals(PDF,Store.read(new FileInputStream(book.file),1024*1024)));ok(!book.autoCache&&fake.get==1);book.readerPage=7;book.seconds=42;activity.store.save();
  // Repeated access to the same cloud path must retain the identical bookshelf item and progress.
  Dav.Item item=dav.list(activity.cloud.current).get(0);ok(activity.rememberCloudBook(dav,item)==book);ok(book.id.equals(id)&&book.readerPage==7&&book.seconds==42);ok(activity.store.books.size()==1);
  // Exercise original file export result handling with a synthetic destination in the app sandbox.
  File exported=new File(activity.getFilesDir(),"synthetic-export.pdf");runOnMainSync(()->{activity.exportBookId=id;activity.exportResult(Activity.RESULT_OK,new Intent().setData(Uri.fromFile(exported)));});waitFor(()->!activity.busy&&exported.length()==PDF.length);ok(Arrays.equals(PDF,Store.read(new FileInputStream(exported),1024*1024)));ok(book.offline()&&book.readerPage==7&&book.seconds==42);
  // Exact single-folder creation and no unintended overwrite or escape.
  ok(dav.createFolder(dav.root,"NewFolder").encodedPath().equals("/books/NewFolder/"));ok(fake.mk==1);ok(dav.createFolder(dav.root,"NewFolder").encodedPath().equals("/books/NewFolder/"));ok(fake.mk==1);try{dav.createFolder(dav.root,"../escape");throw new AssertionError("escaped");}catch(IOException expected){checks++;}
  // DELETE failure must not change original local copy. A successful cloud-only delete leaves it intact.
  try{dav.deleteBook(book);throw new AssertionError("denied delete succeeded");}catch(IOException expected){checks++;}ok(book.offline()&&!book.remote.isEmpty()&&!fake.deleted);fake.denyDelete=false;dav.deleteBook(book);ok(fake.deleted&&book.offline());ok(Arrays.equals(PDF,Store.read(new FileInputStream(book.file),1024*1024)));ok(fake.remove==2);out.putString("stream","PASS "+checks+" cloud merge checks\n");finish(0,out);
 }catch(Throwable e){out.putString("stream","FAIL "+checks+" "+e+"\n");finish(1,out);}}
}
