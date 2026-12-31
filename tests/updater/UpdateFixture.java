package updater.qa;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.accessibility.*;
import org.json.*;
import java.lang.reflect.*;
public class UpdateFixture extends Instrumentation {
 Bundle args; int passed; Activity activity;
 @Override public void onCreate(Bundle b){args=b;start();}
 void ok(boolean cond,String what){if(!cond)throw new AssertionError(what);passed++;}
 String repo,pkg,current,tag;
 Class<?> updater;
 Method compare,parse;
 String json(String t,String url,String asset,boolean draft,boolean pre,String notes)throws Exception{
   String root="https://github.com/entern1t1/"+repo+"/releases/";JSONObject r=new JSONObject();
   r.put("draft",draft).put("prerelease",pre).put("tag_name",t).put("html_url",url==null?root+"tag/"+t:url).put("body",notes);
   JSONArray a=new JSONArray();if(asset!=null)a.put(new JSONObject().put("name",repo+"-"+t.substring(1)+".apk").put("browser_download_url",asset).put("state","uploaded"));
   return r.put("assets",a).toString();
 }
 Object read(String j)throws Exception{return parse.invoke(null,j,repo,current);}
 String field(Object obj,String k)throws Exception{Field f=obj.getClass().getDeclaredField(k);f.setAccessible(true);return (String)f.get(obj);}
 boolean text(AccessibilityNodeInfo n,String s){if(n==null)return false;CharSequence t=n.getText();if(t!=null&&t.toString().contains(s))return true;for(int i=0;i<n.getChildCount();i++)if(text(n.getChild(i),s))return true;return false;}
 boolean waitText(String s){for(int i=0;i<30;i++){try{if(text(getUiAutomation().getRootInActiveWindow(),s))return true;}catch(Exception ignored){}SystemClock.sleep(200);}return false;}
 void launch(String className){Intent i=new Intent().setClassName(pkg,className).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);activity=startActivitySync(i);waitForIdleSync();}
 @Override public void onStart(){Bundle out=new Bundle();try{
 Context c=getTargetContext();pkg=c.getPackageName();repo=pkg.endsWith(".reader")?"PageSpace":"FileSpace";current=c.getPackageManager().getPackageInfo(pkg,0).versionName;
 String mode=args==null?"test":args.getString("mode","test");
 if(mode.equals("seed")){ok(c.getSharedPreferences("update_fixture",0).edit().putString("upgrade_marker","same-signer-synthetic").commit(),"seed");launch(pkg+".MainActivity");ok(activity!=null,"old entry");}
 else{
 ok(c.getSharedPreferences("update_fixture",0).getString("upgrade_marker","").equals("same-signer-synthetic"),"upgrade data");
 updater=c.getClassLoader().loadClass(pkg+".ReleaseUpdater");compare=updater.getDeclaredMethod("compare",String.class,String.class);compare.setAccessible(true);
 parse=updater.getDeclaredMethod("parse",String.class,String.class,String.class);parse.setAccessible(true);
 ok((Integer)compare.invoke(null,"v1.2.10","1.2.9")>0,"numeric compare");
 ok((Integer)compare.invoke(null,"v1.2.0","1.2") == 0,"zero normalization");
 ok((Integer)compare.invoke(null,"v0.12.15","0.12.14")>0,"reader versions");
 ok((Integer)compare.invoke(null,"v1.0.3","1.0.2")>0,"file versions");
 tag="v9.8.7";String root="https://github.com/entern1t1/"+repo+"/releases/",asset=root+"download/"+tag+"/"+repo+"-9.8.7.apk";
 Object x=read(json(tag,null,asset,false,false,"合成测试更新：无需联网。"));
 ok(x!=null&&field(x,"url").equals(asset),"newer exact asset");
 ok(read(json("v"+current,null,null,false,false,"equal"))==null,"equal");
 ok(read(json("v0.0.1",null,null,false,false,"older"))==null,"older");
 ok(read(json(tag,null,asset,true,false,"draft"))==null,"draft");
 ok(read(json(tag,null,asset,false,true,"pre"))==null,"prerelease");
 ok(read(json("v9.8.7-beta",null,null,false,false,"beta"))==null,"nonstable tag");
 ok(field(read(json(tag,null,"https://evil.example/x.apk",false,false,"bad asset")),"url").equals(root+"tag/"+tag),"reject alien asset; verified release fallback");
 boolean rejected=false;try{read(json(tag,"https://evil.example/",asset,false,false,"wrong repo"));}catch(InvocationTargetException e){rejected=true;}ok(rejected,"reject release spoof");
 rejected=false;try{read("{malformed");}catch(InvocationTargetException e){rejected=true;}ok(rejected,"malformed rejected");
 ok(field(read(json(tag,null,asset,false,false,"")), "notes").length()>0,"blank notes fallback");
 StringBuilder large=new StringBuilder();for(int i=0;i<1050;i++)large.append("a");ok(field(read(json(tag,null,asset,false,false,large.toString())), "notes").length()<=1001,"bounded notes");
 launch(pkg+".MainActivity");ok(activity!=null&&!activity.isFinishing(),"actual main launch");
 // Simulate successful release response through production parsing and production presentation.
 Method present=updater.getDeclaredMethod("present",Activity.class,SharedPreferences.class,String.class,x.getClass());present.setAccessible(true);
 runOnMainSync(()->{try{present.invoke(null,activity,c.getSharedPreferences("release_update",0),current,x);}catch(Exception e){throw new RuntimeException(e);}});
 ok(waitText("发现新版本"),"real popup title");
 ok(waitText("下载新版"),"real direct download action");
 ok(waitText("稍后提醒"),"real remind later action");
 ok(waitText("忽略此版本"),"real ignore action");
 if(args.getBoolean("hold",false))SystemClock.sleep(15000);
 }
 out.putString("stream","PASS "+passed+" checks ("+repo+" "+current+")\n");finish(Activity.RESULT_OK,out);
 }catch(Throwable e){out.putString("stream","FAIL "+passed+" checks: "+e.toString()+"\n");finish(Activity.RESULT_CANCELED,out);}}
}