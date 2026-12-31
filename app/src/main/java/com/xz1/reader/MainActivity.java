package com.xz1.reader;
import android.content.*;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
public class MainActivity extends AppCompatActivity {
 Store store; volatile Dav dav; final CloudBrowser cloud=new CloudBrowser(this); final ExecutorService executor=Executors.newSingleThreadExecutor();final ExecutorService syncExecutor=Executors.newSingleThreadExecutor(),downloadExecutor=Executors.newSingleThreadExecutor();
 LinearLayout root,body;SlidingNav nav; FrostRow floatRow; FrameLayout shell,bodyHost; final LinearLayout[] panels=new LinearLayout[4];final boolean[] dirty={true,true,true,true}; boolean dark; int cardColor,accent,selectedBlue; TextView status; LinearProgressIndicator progress;
 ConnectivityManager connectivity; ConnectivityManager.NetworkCallback networkCallback; boolean foreground=false,needSync=true; boolean savedUnavailable=false;boolean syncFailed=false;long lastSync=0,nextAutoSync=0;boolean needProgressSync=false;long openSerial=0;volatile CloudWork syncWork,bookWork;static final Object SYNC_SERIAL=new Object();
 int tab=0; boolean busy=false,flow=false,returning=false; String query="",shelfCollection="",nextMark="",nextMarkBook=""; int shelfFilter=0; final String[] shelfFilters={"全部","可离线","云端","未读","在读","已读","EPUB","PDF"}; final int PICK=31,FRONT=32,FOLDER=33,AVATAR=34,EXPORT_BOOK=36;final ArrayList<Book> justImported=new ArrayList<>();String pickedId,exportBookId; android.graphics.Bitmap avatarBitmap; TextView greetingView,phraseView,quoteView,quoteDate; String greetingStamp="";
 int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(1);return v;}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);return t;}
 MaterialButton button(String s,Runnable r){MaterialButton b=new MaterialButton(this,null,com.google.android.material.R.attr.materialButtonOutlinedStyle);b.setText(s);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(4),0,dp(4),0);b.setAllCaps(false);b.setOnClickListener(v->{if(!busy)r.run();});return b;}
 @Override public void onCreate(Bundle b){getDelegate().setLocalNightMode(getSharedPreferences("appearance",0).getInt("mode",androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES));super.onCreate(b);if(b!=null){pickedId=b.getString("front");exportBookId=b.getString("exportBook");}try{store=new Store(this);}catch(Exception e){new MaterialAlertDialogBuilder(this).setTitle("书库读取失败").setMessage(e.toString()).setPositiveButton("关闭",(d,w)->finish()).show();return;}
  try{dav=CredentialsStore.load(this);}catch(Exception e){dav=null;savedUnavailable=CredentialsStore.hasProfile(this);}
  flow=getPreferences(0).getBoolean("flow",false);avatarBitmap=android.graphics.BitmapFactory.decodeFile(new File(getFilesDir(),"profile-avatar.png").getPath());build();render();connectivity=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
  networkCallback=new ConnectivityManager.NetworkCallback(){@Override public void onAvailable(Network network){runOnUiThread(()->{if(android.os.SystemClock.elapsedRealtime()-lastSync>5000){needSync=true;nextAutoSync=0;}if(foreground&&!returning&&!busy&&dav!=null&&online())maybeSync();refreshCloudStatus();});}};
  try{connectivity.registerDefaultNetworkCallback(networkCallback);}catch(Exception ignored){}
 }
 @Override public void onResume(){super.onResume();foreground=true;homeClock.removeCallbacks(greetingTick);homeClock.post(greetingTick);refreshHomeGreeting();if(returning&&!busy){returning=false;refreshCatalog();if(ProgressSync.enabled(this))needProgressSync=true;}refreshCloudStatus();maybeSync();ReleaseUpdater.schedule(this,"PageSpace",()->foreground&&tab==0&&!busy&&!returning);}
 @Override protected void onPause(){foreground=false;homeClock.removeCallbacks(greetingTick);super.onPause();}
 boolean online(){if(connectivity==null)return false;Network n=connectivity.getActiveNetwork();NetworkCapabilities c=n==null?null:connectivity.getNetworkCapabilities(n);return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);}
 final Jackets jackets=new Jackets(this);
 int ink,muted,paper,surface,green; TextView heading; LinearLayout tools;
 final String[] names={"首页","书架","报告","设置"};
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
 LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-2,1);}
 TextView label(String s,int size,int color){TextView t=text(s,size);t.setTextColor(color);return t;}
 android.graphics.drawable.GradientDrawable shape(int color,int radius){android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 android.graphics.drawable.GradientDrawable panelShape(int color,int radius){android.graphics.drawable.GradientDrawable g=shape(color,radius);g.setStroke(dp(1),dark?0xff2e3440:0xffe4e9f0);return g;}
 android.graphics.drawable.RippleDrawable touchShape(int color,int radius){return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x2096b4ff:0x16365cad),shape(color,radius),shape(0xffffffff,radius));}
 TextView action(String str,Runnable fn){TextView t=label(str,14,green);t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));t.setPadding(dp(10),0,dp(10),0);t.setGravity(Gravity.CENTER);t.setMinimumHeight(dp(46));t.setBackground(touchShape(0x00000000,22));t.setOnClickListener(v->{if(!busy)fn.run();});return t;}
 void build(){
  dark=(getResources().getConfiguration().uiMode&48)==32;
  ink=dark?0xffeef1f6:0xff1c2638;muted=dark?0xffadb7c8:0xff657185;paper=dark?0xff17191e:0xffeff2f7;surface=dark?0xff30343e:0xffdce3ef;green=dark?0xff96b4ff:0xff365cad;accent=green;selectedBlue=0xff3159a8;cardColor=dark?0xff22252c:0xffffffff;
  getWindow().setStatusBarColor(paper);getWindow().setNavigationBarColor(paper);
  getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  shell=new FrameLayout(this);shell.setBackgroundColor(paper);
  root=vertical();root.setPadding(dp(18),dp(9),dp(18),0);shell.addView(root,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout top=row();heading=label("",30,ink);heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));heading.setLetterSpacing(-.025f);top.addView(heading,weight());tools=row();top.addView(tools);root.addView(top,-1,dp(60));
  status=label("",12,muted);status.setVisibility(View.GONE);status.setMinHeight(dp(25));status.setGravity(Gravity.CENTER_VERTICAL);root.addView(status);
  progress=new LinearProgressIndicator(this);progress.setIndeterminate(true);progress.setVisibility(View.GONE);root.addView(progress);
  bodyHost=new FrameLayout(this);root.addView(bodyHost,new LinearLayout.LayoutParams(-1,0,1));body=panel(tab);
  floatRow=new FrostRow();floatRow.setGravity(Gravity.CENTER_VERTICAL);floatRow.setElevation(dp(4));floatRow.setClipChildren(false);floatRow.setClipToPadding(false);
  nav=new SlidingNav();nav.setGravity(Gravity.CENTER);nav.setPadding(dp(4),dp(4),dp(4),dp(4));nav.setElevation(0);int[] ids={R.drawable.home,R.drawable.shelf,R.drawable.chart};
  for(int i=0;i<3;i++){final int j=i;FrameLayout b=new FrameLayout(this);ImageView icon=new ImageView(this);icon.setImageResource(ids[i]);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.TOP|Gravity.CENTER_HORIZONTAL);ip.topMargin=dp(6);b.addView(icon,ip);TextView caption=label(j==2?"统计":names[j],10,muted);caption.setGravity(Gravity.CENTER);caption.setIncludeFontPadding(false);caption.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,dp(13),Gravity.BOTTOM);cp.bottomMargin=dp(5);b.addView(caption,cp);
   b.setContentDescription(names[i]);b.setOnClickListener(v->{if(tab==j&&j==2)stats.menu(v);else if(tab!=j||dirty[j])switchTab(j);});nav.addView(b,new LinearLayout.LayoutParams(0,dp(52),1));}
  floatRow.addView(nav,new LinearLayout.LayoutParams(0,dp(60),1));
  TextView plus=label("+",32,0xfff4f6ff);plus.setTypeface(android.graphics.Typeface.create("sans-serif-light",0));plus.setGravity(Gravity.CENTER);plus.setIncludeFontPadding(false);plus.setBackground(touchShape(0x00000000,40));plus.setContentDescription("导入");plus.setElevation(0);plus.setOnClickListener(v->{v.animate().scaleX(.91f).scaleY(.91f).setDuration(85).withEndAction(()->v.animate().scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(new android.view.animation.OvershootInterpolator(.8f)).start()).start();if(!busy&&managementAllowed())importSheet();});LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(60),dp(60));pp.leftMargin=dp(12);floatRow.addView(plus,pp);
  FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-1,dp(68),Gravity.BOTTOM);fp.setMargins(dp(18),0,dp(18),dp(9));shell.addView(floatRow,fp);setContentView(shell);
 }
 // Small debounced capture of content only. Never capture navigation itself.
 final class FrostRow extends LinearLayout {
  final android.graphics.Paint paint=new android.graphics.Paint(3);
  final android.graphics.Path clip=new android.graphics.Path();
  final android.graphics.RectF rect=new android.graphics.RectF(), backdrop=new android.graphics.RectF();
  android.graphics.Bitmap sample;
  final Runnable capture=this::captureGlass;
  final ViewTreeObserver.OnScrollChangedListener scrollListener=this::requestGlass;
  final ViewTreeObserver.OnGlobalLayoutListener layoutListener=this::requestGlass;
  FrostRow(){super(MainActivity.this);setWillNotDraw(false);}
  void requestGlass(){removeCallbacks(capture);postDelayed(capture,150);}
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();getViewTreeObserver().addOnScrollChangedListener(scrollListener);getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);requestGlass();}
  @Override protected void onDetachedFromWindow(){removeCallbacks(capture);ViewTreeObserver v=getViewTreeObserver();if(v.isAlive()){v.removeOnScrollChangedListener(scrollListener);v.removeOnGlobalLayoutListener(layoutListener);}sample=null;super.onDetachedFromWindow();}
  void captureGlass(){
   if(!isAttachedToWindow()||getWidth()==0||getHeight()==0||root==null)return;
   if(nav!=null&&(nav.pressed||nav.animation!=null||contentSwiping)){requestGlass();return;}
   int w=Math.max(1,Math.min(100,(int)Math.ceil(getWidth()/(float)dp(5))));
   int h=Math.max(1,Math.min(24,(int)Math.ceil(getHeight()/(getWidth()/(float)w))));
   try{
    if(sample==null||sample.getWidth()!=w||sample.getHeight()!=h)sample=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888);
    sample.eraseColor(paper);android.graphics.Canvas c=new android.graphics.Canvas(sample);
    int[] a=new int[2],b=new int[2];getLocationInWindow(a);root.getLocationInWindow(b);
    c.scale(w/(float)getWidth(),h/(float)getHeight());c.translate(b[0]-a[0],b[1]-a[1]);root.draw(c);
    int[] pixels=new int[w*h];sample.getPixels(pixels,0,w,0,0,w,h);int[] tmp=new int[pixels.length];
    for(int pass=0;pass<2;pass++){blur(pixels,tmp,w,h,true);blur(tmp,pixels,w,h,false);}
    sample.setPixels(pixels,0,w,0,0,w,h);
   }catch(RuntimeException ex){sample=null;}
   invalidate();
  }
  void blur(int[] from,int[] to,int w,int h,boolean horizontal){for(int y=0;y<h;y++)for(int x=0;x<w;x++){int r=0,g=0,b=0;for(int k=-2;k<=2;k++){int xx=horizontal?Math.max(0,Math.min(w-1,x+k)):x,yy=horizontal?y:Math.max(0,Math.min(h-1,y+k));int p=from[yy*w+xx];r+=(p>>16)&255;g+=(p>>8)&255;b+=p&255;}to[y*w+x]=0xff000000|((r/5)<<16)|((g/5)<<8)|(b/5);}}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);for(int i=0;i<getChildCount();i++){
   View child=getChildAt(i);rect.set(child.getLeft()+dp(1),child.getTop()+dp(1),child.getRight()-dp(1),child.getBottom()-dp(1));
   float radius=rect.height()/2;clip.reset();clip.addRoundRect(rect,radius,radius,android.graphics.Path.Direction.CW);
   c.save();c.clipPath(clip);paint.setStyle(android.graphics.Paint.Style.FILL);paint.setShader(null);paint.setColor(dark?0xd920242e:0xd9ffffff);
   if(sample!=null&&!contentSwiping){backdrop.set(0,0,getWidth(),getHeight());paint.setColor(0xffffffff);c.drawBitmap(sample,null,backdrop,paint);paint.setColor(dark?0xb820242e:0xb8ffffff);}
   c.drawRect(rect,paint);
   if(i==1){paint.setColor(dark?0xc03159a8:0xde3159a8);c.drawRect(rect,paint);}
   paint.setShader(new android.graphics.LinearGradient(0,rect.top,0,rect.bottom,new int[]{dark?0x33ffffff:0x88ffffff,0x00ffffff,dark?0x18000000:0x0d365cad},null,android.graphics.Shader.TileMode.CLAMP));c.drawRect(rect,paint);paint.setShader(null);c.restore();
   paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(1));paint.setColor(dark?0x59ffffff:0x774b6288);c.drawRoundRect(rect,radius,radius,paint);paint.setStyle(android.graphics.Paint.Style.FILL);
  }}
 }
 final class SlidingNav extends LinearLayout {
  final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  final android.animation.ArgbEvaluator evaluator=new android.animation.ArgbEvaluator();android.graphics.LinearGradient thumbShine;float position=0f,downX,downY,settleScale=1f;boolean hasIndicator=true,dragging=false,pressed=false;int shown=-1;android.animation.ValueAnimator animation,pulse;
  SlidingNav(){super(MainActivity.this);setWillNotDraw(false);setClipChildren(false);setClipToPadding(false);}
  float cell(){return Math.max(1f,(getWidth()-getPaddingLeft()-getPaddingRight())/3f);}
  float thumbPosition(float x){return Math.max(0f,Math.min(2f,(x-getPaddingLeft()-cell()/2f)/cell()));}
  int target(float x){return Math.max(0,Math.min(2,(int)((x-getPaddingLeft())/cell())));}
  void colors(int selected){shown=selected;for(int i=0;i<getChildCount();i++){FrameLayout child=(FrameLayout)getChildAt(i);ImageView icon=(ImageView)child.getChildAt(0);float mix=selected<0?0f:Math.max(0f,1f-Math.abs(position-i));int color=(int)evaluator.evaluate(mix,muted,0xffeaf1ff);icon.setColorFilter(color);icon.setScaleX(1f+.08f*mix);icon.setScaleY(1f+.08f*mix);((TextView)child.getChildAt(1)).setTextColor(color);child.setSelected(i==tab);}}
  void pulseIndicator(){if(pulse!=null)pulse.cancel();pulse=android.animation.ValueAnimator.ofFloat(.97f,1.035f,1f);pulse.setDuration(230);pulse.setInterpolator(new android.view.animation.DecelerateInterpolator());pulse.addUpdateListener(a->{settleScale=(Float)a.getAnimatedValue();invalidate();});pulse.start();}
  void cancelAnimation(){if(animation!=null){android.animation.ValueAnimator old=animation;animation=null;old.cancel();}}
  void choose(int selected){cancelAnimation();if(selected>=3){hasIndicator=false;colors(-1);invalidate();return;}hasIndicator=true;colors(selected);if(!isLaidOut()||Math.abs(position-selected)<.015f){position=selected;colors(selected);invalidate();return;}animation=android.animation.ValueAnimator.ofFloat(position,(float)selected);animation.setDuration(220);animation.setInterpolator(new android.view.animation.DecelerateInterpolator());animation.addUpdateListener(a->{position=(Float)a.getAnimatedValue();colors(selected);invalidate();});animation.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){if(animation==a){animation=null;pulseIndicator();if(floatRow!=null)floatRow.requestGlass();}}});animation.start();}
  void slideTo(float p){hasIndicator=true;position=Math.max(0f,Math.min(2f,p));colors(Math.round(position));previewContentSwipe(position);invalidate();if(floatRow!=null)floatRow.invalidate();}
  void finishSlide(int destination,boolean commit){
   if(commit&&destination!=tab){switchTab(destination);}
   else{clearContentSwipe();choose(tab);}
  }
  void settleSlide(int destination,boolean commit){
   cancelAnimation();if(destination<0||destination>2){clearContentSwipe();choose(tab);return;}
   if(Math.abs(position-destination)<.015f){slideTo(destination);finishSlide(destination,commit);pulseIndicator();if(floatRow!=null)floatRow.requestGlass();return;}
   android.animation.ValueAnimator animator=android.animation.ValueAnimator.ofFloat(position,(float)destination);animation=animator;animator.setDuration(220);animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
   animator.addUpdateListener(a->slideTo((Float)a.getAnimatedValue()));
   animator.addListener(new android.animation.AnimatorListenerAdapter(){boolean cancelled=false;@Override public void onAnimationCancel(android.animation.Animator a){cancelled=true;}@Override public void onAnimationEnd(android.animation.Animator a){if(cancelled||animation!=animator)return;animation=null;finishSlide(destination,commit);pulseIndicator();if(floatRow!=null)floatRow.requestGlass();}});
   animator.start();
  }
  @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);thumbShine=null;}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);if(!hasIndicator)return;float l=getPaddingLeft()+position*cell(),t=getPaddingTop(),r=l+cell(),b=getHeight()-getPaddingBottom();float cx=(l+r)/2f,cy=(t+b)/2f;float f=dragging?1f:settleScale;c.save();c.scale(f,f,cx,cy);paint.setColor(selectedBlue);c.drawRoundRect(l,t,r,b,(b-t)/2,(b-t)/2,paint);if(thumbShine==null)thumbShine=new android.graphics.LinearGradient(0,t,0,b,new int[]{0x35ffffff,0x00ffffff,0x15000000},null,android.graphics.Shader.TileMode.CLAMP);paint.setShader(thumbShine);c.drawRoundRect(l,t,r,b,(b-t)/2,(b-t)/2,paint);paint.setShader(null);c.restore();}
  @Override public boolean dispatchTouchEvent(MotionEvent e){int action=e.getActionMasked();float x=e.getX(),y=e.getY();
   if(action==MotionEvent.ACTION_DOWN){if(pulse!=null)pulse.cancel();settleScale=1f;cancelAnimation();if(contentSwiping){clearContentSwipe();if(tab<3)position=tab;}downX=x;downY=y;dragging=false;pressed=true;getParent().requestDisallowInterceptTouchEvent(true);return true;}
   if(action==MotionEvent.ACTION_MOVE&&pressed){if(Math.abs(x-downX)>dp(7)){dragging=true;}if(dragging){slideTo(thumbPosition(x));if(floatRow!=null)floatRow.invalidate();}return true;}
   if(action==MotionEvent.ACTION_UP&&pressed){pressed=false;getParent().requestDisallowInterceptTouchEvent(false);int t=dragging?Math.round(thumbPosition(x)):target(x);boolean wasDrag=dragging;dragging=false;
    if(wasDrag){slideTo(thumbPosition(x));settleSlide(t,true);}
    else if(t!=tab&&tab<3){position=tab;settleSlide(t,true);}
    else if(t>=0&&t<getChildCount()){getChildAt(t).performClick();clearContentSwipe();choose(tab);}if(floatRow!=null)floatRow.requestGlass();return true;}
   if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){boolean slide=dragging||contentSwiping;pressed=false;dragging=false;getParent().requestDisallowInterceptTouchEvent(false);if(slide&&tab<3)settleSlide(tab,false);else{clearContentSwipe();choose(tab);}if(floatRow!=null)floatRow.requestGlass();return true;}return pressed;
  }
  @Override protected void onDetachedFromWindow(){cancelAnimation();if(pulse!=null)pulse.cancel();super.onDetachedFromWindow();}
 }
 void chrome(){
  heading.setText(tab==2?stats.title():new String[]{"页间","书架","统计","设置"}[tab]);tools.removeAllViews();
  if(tab==1)tools.addView(action(flow?"网格":"封面流",()->{flow=!flow;getPreferences(0).edit().putBoolean("flow",flow).apply();refreshTab();}));
  if(tab<=1)tools.addView(action("同步",()->sync(true)));
  if(tab==2&&stats.page!=0)tools.addView(action("返回",()->stats.open(0)));if(tab!=3){ImageView gear=new ImageView(this);gear.setImageResource(R.drawable.gear);gear.setColorFilter(muted);gear.setPadding(dp(11),dp(11),dp(11),dp(11));gear.setBackground(touchShape(0x00000000,24));gear.setContentDescription("设置");gear.setOnClickListener(v->switchTab(3));tools.addView(gear,dp(44),dp(44));}
  else tools.addView(action("返回",()->switchTab(0)));
  nav.choose(tab);if(floatRow!=null)floatRow.requestGlass();
  body.setPadding(0,0,0,tab==1?dp(84):0);
 }
 void importSheet(){
  com.google.android.material.bottomsheet.BottomSheetDialog sheet=new com.google.android.material.bottomsheet.BottomSheetDialog(this);
  LinearLayout v=vertical();v.setPadding(dp(22),dp(12),dp(22),dp(28));v.setBackground(panelShape(cardColor,26));View handle=new View(this);handle.setBackground(shape(muted,4));LinearLayout.LayoutParams grip=new LinearLayout.LayoutParams(dp(34),dp(4));grip.gravity=Gravity.CENTER;grip.bottomMargin=dp(18);v.addView(handle,grip);
  TextView title=label("导入",26,ink);title.setTypeface(null,1);v.addView(title);TextView intro=label("选择 EPUB 或 PDF，可多选并保留原文件。也可直接浏览云端书库。",14,muted);intro.setPadding(0,dp(12),0,dp(18));v.addView(intro);
  sheetAction(v,"选择文件",()->{sheet.dismiss();pick();});sheetAction(v,"选择文件夹书籍",()->{sheet.dismiss();pickFolder();});sheetAction(v,"云端书库",()->{sheet.dismiss();cloud.open();});sheet.setContentView(v);sheet.show();
 }
 void sheetAction(LinearLayout v,String title,Runnable fn){TextView x=label(title,16,ink);x.setTypeface(null,1);x.setGravity(Gravity.CENTER);x.setBackground(touchShape(surface,20));x.setOnClickListener(w->fn.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.bottomMargin=dp(10);v.addView(x,p);} void message(String s){if(!isFinishing())new MaterialAlertDialogBuilder(this).setTitle("提示").setMessage(s==null?"操作失败":s).setPositiveButton("确定",null).show();}
 interface Task{void run()throws Exception;}
 interface Failed{void accept(String error);}
 void job(String label,Task task,Runnable done){job(label,task,done,this::message);}
 void job(String label,Task task,Runnable done,Failed failed){if(busy||!managementAllowed())return;busy=true;status.setOnClickListener(null);status.setVisibility(View.VISIBLE);progress.setVisibility(View.VISIBLE);status.setText(label);executor.execute(()->{String error=null;try{task.run();}catch(Exception e){error=e.getMessage()==null?e.toString():e.getMessage();}final String err=error;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;busy=false;status.setVisibility(View.GONE);progress.setVisibility(View.GONE);status.setText(err==null?"就绪":"操作未完成 · "+err);render();if(err==null&&done!=null)done.run();else if(err!=null&&failed!=null)failed.accept(err);refreshCloudStatus();});});}
  LinearLayout panel(int which){if(panels[which]==null){LinearLayout v=vertical();v.setVisibility(View.GONE);bodyHost.addView(v,new FrameLayout.LayoutParams(-1,-1));panels[which]=v;}return panels[which];}
 boolean contentSwiping=false;
 void ensureSwipePanel(int index){
  LinearLayout next=panel(index);if(!dirty[index])return;
  if(busy){if(next.getChildCount()==0){TextView wait=label("书库同步中…",14,muted);wait.setGravity(Gravity.CENTER);next.addView(wait,new LinearLayout.LayoutParams(-1,dp(90)));}return;}
  int originalTab=tab;LinearLayout originalBody=body;
  try{tab=index;body=next;next.setPadding(0,0,0,index==1?dp(84):0);populate();}
  finally{tab=originalTab;body=originalBody;}
 }
 void previewContentSwipe(float value){
  if(bodyHost==null||bodyHost.getWidth()<=0)return;float p=Math.max(0f,Math.min(2f,value));contentSwiping=true;bodyHost.setClipChildren(true);
  int left=(int)Math.floor(p),right=Math.min(2,left+1);float width=bodyHost.getWidth();
  ensureSwipePanel(left);if(right!=left&&p-left>.001f)ensureSwipePanel(right);
  for(int i=0;i<panels.length;i++){LinearLayout view=panels[i];if(view==null)continue;
   if(i==left||(i==right&&p-left>.001f)){view.setVisibility(View.VISIBLE);view.setTranslationX((i-p)*width);}
   else{view.setVisibility(View.GONE);view.setTranslationX(0);}
  }
  int nearest=Math.round(p);heading.setText(nearest==2?stats.title():new String[]{"页间","书架","统计"}[nearest]);heading.setAlpha(1f-.6f*Math.abs(nearest-p));heading.setTranslationX((nearest-p)*dp(54));tools.setAlpha(.40f);
 }
 void clearContentSwipe(){
  contentSwiping=false;for(int i=0;i<panels.length;i++){LinearLayout view=panels[i];if(view!=null){view.setTranslationX(0);view.setVisibility(i==tab?View.VISIBLE:View.GONE);}}
  heading.setTranslationX(0);heading.setAlpha(1f);tools.setAlpha(1f);heading.setText(tab==2?stats.title():new String[]{"页间","书架","统计","设置"}[tab]);
 }
 void switchTab(int which){if(bodyHost==null)return;contentSwiping=false;tab=which;for(LinearLayout p:panels)if(p!=null){p.setTranslationX(0);p.setVisibility(View.GONE);}body=panel(which);body.setVisibility(View.VISIBLE);heading.setTranslationX(0);heading.setAlpha(1f);tools.setAlpha(1f);chrome();if(dirty[which]){if(busy){if(body.getChildCount()==0){TextView wait=label("书库同步中…",14,muted);wait.setGravity(Gravity.CENTER);body.addView(wait,new LinearLayout.LayoutParams(-1,dp(90)));}}else populate();}}
 void populate(){if(busy||body==null)return;body.removeAllViews();dirty[tab]=false;switch(tab){case 0:home();break;case 1:shelf();break;case 2:report();break;default:settings();}}
 void refreshTab(){dirty[tab]=true;switchTab(tab);}
 void render(){if(bodyHost==null)return;Arrays.fill(dirty,true);switchTab(tab);}
 LinearLayout scrollBody(){ScrollView s=new ScrollView(this);LinearLayout v=vertical();v.setPadding(0,dp(8),0,dp(92));s.setClipToPadding(false);s.setVerticalScrollBarEnabled(false);s.addView(v);body.addView(s,new LinearLayout.LayoutParams(-1,0,1));return v;}
 void header(LinearLayout v,String s){TextView t=text(s,20);t.setTypeface(null,1);t.setPadding(0,dp(12),0,dp(8));v.addView(t);}
 List<Book> sorted(){List<Book> a=new ArrayList<>(store.books);a.sort((x,y)->Long.compare(y.last,x.last));return a;}
 void bindBook(View v,Jacket cover,Book b){
  cover.book=b;cover.invalidate();jackets.bind(cover,b);v.setContentDescription(b.title+" "+b.author+(b.offline()?" 可离线":" 云端"));
  v.setOnClickListener(x->{if(!busy)open(b);});v.setOnLongClickListener(x->{if(!busy&&managementAllowed())bookActions(b);return true;});
 }
 final String[] dailyLines={
 "书页一翻，世界便宽了些。","今天，也给自己留一点安静。","光落在纸上，心慢慢静下来。","慢一点，让文字走近你。","不必读得快，读得自在就好。","此刻的书页，只属于你。","一页之间，也藏着很远的地方。","在字里行间，给时间一张座位。","生活很忙，书里总有余地。","今天的阅读，是留给自己的礼物。","把喧嚣留在门外，把故事带进心里。","读几页，便是另一种呼吸。","即使只是几行，也不算白过。","别急着读完，慢慢遇见。","翻到哪里，哪里便是此刻。","读书不为赶路，也能看见远方。","今日的故事，还在等你。","愿你在书里找到片刻自在。","在字与字之间，听见自己的声音。","每次打开书，都是一个小小的出发。","不必追赶每一天，留一页给自己。","一些答案，就藏在没有答案的书里。","书里的世界，不必急着离开。","让文字陪你度过平常的一天。","今天也有值得停留的句子。","带着好奇翻开下一页。","有时一盏灯、一本书，已经足够。","小小的书页，也能装下辽阔。","不求读完，只求读过。","每页都有自己的天气。","给生活添一行温柔的注脚。","世界太快，文字可以慢一点。","翻页的声音，是此刻的节拍。","安静下来，故事才刚开始。","读到喜欢的地方，不妨多停一会儿。","愿今天的你，也能与一本好书相遇。","把未说的话，交给文字。","读书时，不必成为任何人。","轻轻翻一页，便走进一段旅程。","再普通的日子，也有值得记住的一页。","书不会催你，照自己的速度读。","给思绪一个可以休息的地方。","书中的远方，可能比想象更近。","今天不妨与自己的思绪独处。","在这一页，和未知打个照面。","文字落下，时间浮起来。","总有一个故事，适合此刻的心情。","每一页都是一次看世界的新机会。","今天的阅读，可以从一句话开始。","在书与生活之间，留下一点缝隙。","愿你翻过的是书页，也是新的风景。","不必把每个故事读成道理。","允许自己只读喜欢的部分。","在段落的停顿里，找回一点节奏。","一本书，是一场不必预约的相遇。","此刻什么也不用证明，只管读。","好好生活，也好好翻页。","今天的世界，先从这一页开始。","让注意力从远处回来，落在文字上。","一行文字，也足以让日常有所不同。"
 };
 android.content.SharedPreferences profilePrefs(){return getSharedPreferences("reader-profile",0);}
 String profileName(){String n=profilePrefs().getString("name","读者").trim();return n.isEmpty()?"读者":n;}
 String greet(){int h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);return h>=5&&h<11?"早上好":h<14&&h>=11?"中午好":h>=14&&h<18?"下午好":"晚上好";}
 String dailyLine(){String key=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());android.content.SharedPreferences p=getSharedPreferences("daily-line",0);int old=p.getInt("index",-1);if(key.equals(p.getString("day",""))&&old>=0&&old<dailyLines.length)return dailyLines[old];int ix=new Random().nextInt(dailyLines.length-(old>=0&&old<dailyLines.length?1:0));if(old>=0&&old<dailyLines.length&&ix>=old)ix++;p.edit().putString("day",key).putInt("index",ix).apply();return dailyLines[ix];}
 void refreshHomeGreeting(){if(greetingView!=null)greetingView.setText(greet()+"，"+profileName());if(phraseView!=null)phraseView.setText(dailyLine());if(quoteView!=null){int ix=getSharedPreferences("daily-line",0).getInt("index",0);quoteView.setText(dailyLines[(ix+23)%dailyLines.length]);}if(quoteDate!=null)quoteDate.setText(new SimpleDateFormat("M月d日 EEEE",Locale.CHINA).format(new Date()));}
 final android.os.Handler homeClock=new android.os.Handler(android.os.Looper.getMainLooper());
 final Runnable greetingTick=new Runnable(){public void run(){if(foreground){refreshHomeGreeting();homeClock.postDelayed(this,60000);}}};
 ImageView avatar(int size,Runnable click){ImageView v=new ImageView(this);v.setBackground(shape(surface,size));v.setClipToOutline(true);v.setScaleType(ImageView.ScaleType.CENTER_CROP);if(avatarBitmap!=null){v.setImageBitmap(avatarBitmap);}else{v.setImageResource(R.drawable.avatar_outline);v.setColorFilter(muted);int p=dp(size/5);v.setPadding(p,p,p,p);}v.setContentDescription("个人头像");v.setOnClickListener(w->click.run());return v;}
 void home(){
  LinearLayout v=scrollBody();List<Book> a=sorted();
  Map<String,Long> days=new HashMap<>();String todayKey=date(midnight());for(Book b:a){Iterator<String> keys=b.days.keys();while(keys.hasNext()){String k=keys.next();days.put(k,days.getOrDefault(k,0L)+b.days.optLong(k));}}
  Calendar today=midnight(),c=(Calendar)today.clone();if(days.getOrDefault(todayKey,0L)<1800)c.add(Calendar.DATE,-1);int streak=0;while(days.getOrDefault(date(c),0L)>=1800){streak++;c.add(Calendar.DATE,-1);}
  LinearLayout week=row();TextView wk=label("本周阅读",12,muted);week.addView(wk,weight());Calendar monday=(Calendar)today.clone();monday.add(Calendar.DATE,-((monday.get(Calendar.DAY_OF_WEEK)+5)%7));for(int i=0;i<7;i++){boolean goal=days.getOrDefault(date(monday),0L)>=1800;TextView dot=label(goal?"✓":"",12,goal?0xfff5f8ff:muted);dot.setGravity(Gravity.CENTER);android.graphics.drawable.GradientDrawable ring=shape(goal?selectedBlue:0x00000000,20);if(!goal)ring.setStroke(dp(1),muted);dot.setBackground(ring);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(dp(17),dp(17));q.leftMargin=dp(5);week.addView(dot,q);monday.add(Calendar.DATE,1);}week.setBackground(panelShape(cardColor,20));week.setPadding(dp(12),dp(11),dp(12),dp(11));LinearLayout.LayoutParams weekLayout=new LinearLayout.LayoutParams(-1,-2);weekLayout.bottomMargin=dp(20);v.addView(week,weekLayout);
  LinearLayout hello=row();hello.setGravity(Gravity.CENTER_VERTICAL);LinearLayout wording=vertical();greetingView=label("",15,muted);wording.addView(greetingView);phraseView=label("",25,ink);phraseView.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));phraseView.setLetterSpacing(-.025f);phraseView.setPadding(0,dp(7),dp(8),0);phraseView.setLineSpacing(dp(2),1f);wording.addView(phraseView);hello.addView(wording,weight());hello.addView(avatar(49,()->switchTab(3)),dp(49),dp(49));v.addView(hello);refreshHomeGreeting();
  LinearLayout pair=row();pair.setGravity(Gravity.TOP);LinearLayout.LayoutParams pairParams=cardParams();pairParams.topMargin=dp(22);v.addView(pair,pairParams);
  int wide=getResources().getDisplayMetrics().widthPixels-dp(48),cardWidth=Math.max(dp(100),wide/2),cardHeight=Math.max(dp(180),Math.min(dp(205),cardWidth));FrameLayout latest=new FrameLayout(this);latest.setBackground(panelShape(cardColor,24));latest.setClipToOutline(true);LinearLayout.LayoutParams lp1=new LinearLayout.LayoutParams(0,cardHeight,1);lp1.rightMargin=dp(6);pair.addView(latest,lp1);
  TextView ghost=label("继续阅读",13,muted);ghost.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));FrameLayout.LayoutParams ghostLayout=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);ghostLayout.leftMargin=dp(15);ghostLayout.topMargin=dp(14);latest.addView(ghost,ghostLayout);if(!a.isEmpty()){Book book=a.get(0);Jacket cover=new Jacket(this);int w=Math.min(dp(102),Math.min((int)(cardWidth*.64f),(int)((cardHeight-dp(50))/1.48f)));FrameLayout.LayoutParams jp=new FrameLayout.LayoutParams(w,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);jp.bottomMargin=dp(13);latest.addView(cover,jp);bindBook(latest,cover,book);}else{TextView add=label("＋",38,accent);add.setGravity(Gravity.CENTER);latest.addView(add,new FrameLayout.LayoutParams(-1,-1));latest.setOnClickListener(w->importSheet());latest.setContentDescription("导入第一本书");}
  LinearLayout target=cardPanel();target.setBackground(panelShape(cardColor,24));LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(0,cardHeight,1);lp2.leftMargin=dp(6);pair.addView(target,lp2);long mins=days.getOrDefault(todayKey,0L)/60;TextView todayLabel=label("今日阅读",13,muted);todayLabel.setPadding(0,0,0,dp(7));target.addView(todayLabel);TextView value=label(mins+" 分钟",24,accent);value.setTypeface(null,1);target.addView(value);target.addView(label("/ 30 分钟",13,muted));bar(target,Math.min(1f,mins/30f),accent);View flex=new View(this);target.addView(flex,new LinearLayout.LayoutParams(1,0,1));TextView streakText=label("连续 "+streak+" 天",15,ink);streakText.setTypeface(null,1);target.addView(streakText);target.setOnClickListener(w->switchTab(2));target.setContentDescription("今日阅读 "+mins+" 分钟，目标 30 分钟");
  LinearLayout todayCard=cardPanel();todayCard.setBackground(panelShape(dark?0xff283145:0xffe5edf9,24));LinearLayout titleRow=row();TextView mark=label("“",37,accent);mark.setTypeface(null,1);titleRow.addView(mark,weight());LinearLayout meta=vertical();TextView cap=label("今日寄语",16,ink);cap.setTypeface(null,1);cap.setGravity(Gravity.RIGHT);meta.addView(cap);quoteDate=label(new SimpleDateFormat("M月d日 EEEE",Locale.CHINA).format(new Date()),12,muted);quoteDate.setGravity(Gravity.RIGHT);meta.addView(quoteDate);titleRow.addView(meta);todayCard.addView(titleRow);quoteView=label("",14,ink);quoteView.setPadding(0,dp(6),0,0);todayCard.addView(quoteView);v.addView(todayCard,cardParams());refreshHomeGreeting();
  LinearLayout recently=cardPanel();v.addView(recently,cardParams());LinearLayout head=row();TextView recentTitle=label("最近在读",18,ink);recentTitle.setTypeface(null,1);head.addView(recentTitle,weight());head.addView(action("全部  ›",()->switchTab(1)));recently.addView(head);
  ArrayList<Book> read=new ArrayList<>();for(Book b:a)if(b.last>0)read.add(b);if(read.isEmpty()){TextView empty=label("读过的书会留在这里。",13,muted);empty.setPadding(0,dp(8),0,dp(12));recently.addView(empty);}else{HorizontalScrollView rail=new HorizontalScrollView(this);rail.setHorizontalScrollBarEnabled(false);LinearLayout r=row();rail.addView(r);int w=Math.max(dp(82),(getResources().getDisplayMetrics().widthPixels-dp(78))/3);for(Book b:read.subList(0,Math.min(9,read.size()))){Tile t=new Tile(false);t.bind(b);r.addView(t,w,-2);}recently.addView(rail);}
 }
 void chooseAvatar(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(i,AVATAR);}
 void editName(){EditText field=new EditText(this);field.setSingleLine();field.setText(profileName());field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});field.selectAll();LinearLayout box=vertical();box.setPadding(dp(22),dp(8),dp(22),0);box.addView(field,-1,-2);new MaterialAlertDialogBuilder(this).setTitle("修改昵称").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{String n=field.getText().toString().trim();profilePrefs().edit().putString("name",n.isEmpty()?"读者":n).apply();dirty[0]=true;refreshHomeGreeting();refreshTab();}).show();}
 void avatarMenu(){new MaterialAlertDialogBuilder(this).setTitle("头像").setItems(new String[]{"选择图片","恢复默认头像"},(d,w)->{if(w==0)chooseAvatar();else{new File(getFilesDir(),"profile-avatar.png").delete();avatarBitmap=null;dirty[0]=true;refreshTab();}}).show();}
 android.graphics.Bitmap avatarFrom(Uri uri)throws Exception{android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){android.graphics.BitmapFactory.decodeStream(in,null,opts);}if(opts.outWidth<=0||opts.outHeight<=0)throw new IOException("图片无法读取");opts.inJustDecodeBounds=false;opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>768)opts.inSampleSize*=2;android.graphics.Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=android.graphics.BitmapFactory.decodeStream(in,null,opts);}if(b==null)throw new IOException("无法读取图片");int size=Math.min(b.getWidth(),b.getHeight());android.graphics.Bitmap square=android.graphics.Bitmap.createBitmap(b,(b.getWidth()-size)/2,(b.getHeight()-size)/2,size,size);return android.graphics.Bitmap.createScaledBitmap(square,384,384,true);}
 void saveAvatar(Uri uri){executor.execute(()->{try{android.graphics.Bitmap bmp=avatarFrom(uri);android.util.AtomicFile file=new android.util.AtomicFile(new File(getFilesDir(),"profile-avatar.png"));FileOutputStream out=file.startWrite();try{if(!bmp.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))throw new IOException("保存头像失败");file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}runOnUiThread(()->{if(isFinishing()||isDestroyed())return;avatarBitmap=bmp;dirty[0]=true;dirty[3]=true;switchTab(tab);});}catch(Exception e){runOnUiThread(()->message(e.getMessage()));}});} class Tile extends LinearLayout{
  Jacket jacket;TextView title,by;
  Tile(boolean large){super(MainActivity.this);setOrientation(VERTICAL);setPadding(dp(6),dp(6),dp(6),dp(15));jacket=new Jacket(MainActivity.this);addView(jacket,-1,-2);
   title=label("",large?19:14,ink);title.setTypeface(null,1);title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(0,dp(9),0,dp(3));addView(title);
   by=label("",large?14:12,muted);by.setSingleLine();by.setEllipsize(TextUtils.TruncateAt.END);addView(by);
   if(large){title.setGravity(Gravity.CENTER);by.setGravity(Gravity.CENTER);}}
  void bind(Book b){title.setText(b.title);by.setText((b.offline()?(b.autoCache?"已缓存 · ":"离线 · "):"云端 · ")+(b.author.isEmpty()?b.format.toUpperCase(Locale.ROOT):b.author)+(b.locations>0?" · "+b.percent()+"%":""));bindBook(this,jacket,b);}
 }
 boolean matchesShelf(Book b){if(!shelfCollection.isEmpty()&&!shelfCollection.equals(b.collection))return false;switch(shelfFilter){case 1:return b.offline();case 2:return !b.remote.isEmpty();case 3:return b.last==0&&b.progressAt==0;case 4:return (b.last>0||b.progressAt>0)&&b.percent()<100;case 5:return b.locations>0&&b.percent()>=100;case 6:return b.format.equals("epub");case 7:return b.format.equals("pdf");default:return true;}}
 void shelfFilterDialog(){new MaterialAlertDialogBuilder(this).setTitle("书架筛选").setSingleChoiceItems(shelfFilters,shelfFilter,(d,w)->{shelfFilter=w;d.dismiss();render();}).setNegativeButton("取消",null).show();}
 void collectionsDialog(){TreeSet<String> set=new TreeSet<>();for(Book b:store.books)if(!b.collection.isEmpty())set.add(b.collection);ArrayList<String> names=new ArrayList<>(set);String[] show=new String[names.size()+1];show[0]="全部合集";for(int i=0;i<names.size();i++)show[i+1]=names.get(i);new MaterialAlertDialogBuilder(this).setTitle("合集").setItems(show,(d,w)->{shelfCollection=w==0?"":names.get(w-1);render();}).setNegativeButton("取消",null).show();}
 void changeCollection(Book b){LinearLayout box=vertical();box.setPadding(dp(20),dp(8),dp(20),dp(8));EditText edit=infoInput(box,"合集名称（留空移出合集）",b.collection,48);TreeSet<String> set=new TreeSet<>();for(Book item:store.books)if(!item.collection.isEmpty())set.add(item.collection);for(String n:set){TextView t=action(n,()->edit.setText(n));box.addView(t);}new MaterialAlertDialogBuilder(this).setTitle("设置合集").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{b.collection=edit.getText().toString().trim();try{store.save();render();}catch(Exception e){message(e.getMessage());}}).show();}
 void excerptsDialog(){String[] kinds={"全部摘录","划线","笔记","书签"};new MaterialAlertDialogBuilder(this).setTitle("摘录整理").setItems(kinds,(d,w)->showExcerpts(w)).setNegativeButton("关闭",null).show();}
 void showExcerpts(int kind){ArrayList<Book> books=new ArrayList<>();ArrayList<Mark> marks=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();for(Book b:sorted())for(Mark m:Mark.all(b)){if(kind==1&&!m.type.equals("highlight")||kind==2&&!m.type.equals("note")||kind==3&&!m.type.equals("bookmark"))continue;books.add(b);marks.add(m);labels.add(b.title+" · "+m.summary());}if(labels.isEmpty()){message("暂无摘录");return;}new MaterialAlertDialogBuilder(this).setTitle("摘录 · "+labels.size()+" 条").setItems(labels.toArray(new String[0]),(d,w)->excerptDetail(books.get(w),marks.get(w))).setNeutralButton("复制全部",(d,w)->{StringBuilder all=new StringBuilder();for(int i=0;i<marks.size();i++){Mark m=marks.get(i);all.append("《").append(books.get(i).title).append("》 ").append(m.title()).append("\n").append(m.quote).append("\n").append(m.note).append("\n\n");}copyExcerpt(all.toString());}).setNegativeButton("关闭",null).show();}
 void copyExcerpt(String text){android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cb.setPrimaryClip(android.content.ClipData.newPlainText("页间摘录",text));Toast.makeText(this,"已复制摘录",Toast.LENGTH_SHORT).show();}
 void excerptDetail(Book b,Mark m){new MaterialAlertDialogBuilder(this).setTitle(b.title+" · "+m.title()).setMessage((m.quote.isEmpty()?"":m.quote+"\n\n")+(m.note.isEmpty()?"":m.note+"\n\n")+"位置 · "+(m.chapter+1)).setPositiveButton("跳转阅读",(d,w)->{nextMark=m.id;nextMarkBook=b.id;open(b);}).setNeutralButton("复制",(d,w)->copyExcerpt(m.quote+"\n"+m.note)).setNegativeButton("返回",null).show();}
 void shelf(){
  TextView shelfCount=label("共 "+store.books.size()+" 本",14,muted);shelfCount.setPadding(dp(2),0,0,dp(10));LinearLayout shelfHead=row();shelfHead.addView(shelfCount,weight());shelfHead.addView(action("云端书库",cloud::open),-2,dp(40));body.addView(shelfHead,-1,-2);
  EditText field=new EditText(this);field.setSingleLine(true);field.setHint("搜索书名、作者或路径");field.setTextSize(15);field.setText(query);field.setBackground(panelShape(cardColor,24));field.setTextColor(ink);field.setHintTextColor(muted);field.setPadding(dp(18),0,dp(18),0);body.addView(field,-1,dp(46));LinearLayout filters=row();filters.setPadding(0,dp(5),0,0);filters.addView(action("筛选 · "+shelfFilters[shelfFilter],this::shelfFilterDialog),weight());filters.addView(action(shelfCollection.isEmpty()?"合集":"合集 · "+shelfCollection,this::collectionsDialog),weight());filters.addView(action("摘录",this::excerptsDialog),dp(60),dp(40));body.addView(filters,-1,dp(46));
  androidx.recyclerview.widget.RecyclerView list=new androidx.recyclerview.widget.RecyclerView(this);list.setClipToPadding(false);body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  TextView empty=label("没有匹配的书籍",15,muted);empty.setGravity(Gravity.CENTER);body.addView(empty,-1,dp(64));
  int wide=getResources().getDisplayMetrics().widthPixels-dp(36);
  int size=Math.min((int)(wide*.64f),Math.max(dp(130),(int)((getResources().getDisplayMetrics().heightPixels-dp(320))*.64f)));
  if(flow){
   list.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this,0,false));new androidx.recyclerview.widget.LinearSnapHelper().attachToRecyclerView(list);
   int pad=(wide-size)/2;list.setPadding(pad,dp(28),pad,0);
   Runnable transform=()->{for(int k=0;k<list.getChildCount();k++){View t=list.getChildAt(k);float f=Math.max(-1f,Math.min(1f,(t.getLeft()+t.getWidth()/2f-list.getWidth()/2f)/size));float sc=1-.19f*Math.abs(f);t.setScaleX(sc);t.setScaleY(sc);t.setRotationY(-24*f);t.setTranslationX(-size*.14f*f);t.setTranslationZ(dp(8)*(1-Math.abs(f)));}};
   list.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener(){public void onScrolled(androidx.recyclerview.widget.RecyclerView r,int x,int y){transform.run();}});list.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->transform.run());
  }else{list.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this,Math.max(3,wide/dp(125))));list.setPadding(0,dp(12),0,0);}
  List<Book> items=new ArrayList<>();boolean large=flow;
  class Holder extends androidx.recyclerview.widget.RecyclerView.ViewHolder{Tile tile;Holder(Tile v){super(v);tile=v;}}
  androidx.recyclerview.widget.RecyclerView.Adapter<Holder> adapter=new androidx.recyclerview.widget.RecyclerView.Adapter<Holder>(){
   public Holder onCreateViewHolder(ViewGroup parent,int type){Tile tile=new Tile(large);tile.setLayoutParams(new androidx.recyclerview.widget.RecyclerView.LayoutParams(large?size:-1,-2));return new Holder(tile);}
   public void onBindViewHolder(Holder holder,int n){holder.tile.bind(items.get(n));}
   public int getItemCount(){return items.size();}
  };list.setAdapter(adapter);
  Runnable filter=()->{items.clear();for(Book b:sorted())if(matchesShelf(b)&&(b.title+" "+b.author+" "+Uri.decode(b.remote)).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))items.add(b);adapter.notifyDataSetChanged();shelfCount.setText("共 "+store.books.size()+" 本"+(query.isEmpty()&&shelfFilter==0&&shelfCollection.isEmpty()?"":" · 匹配 "+items.size()+" 本"));list.setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);empty.setVisibility(items.isEmpty()?View.VISIBLE:View.GONE);};
  field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){query=s.toString();if(!busy)filter.run();}public void afterTextChanged(Editable e){}});filter.run();
 }
 String duration(long s){
  if(s<60)return s+" 秒";
  if(s<3600)return s/60+" 分钟";
  return s/3600+" 小时"+(s%3600<60?"":" "+s%3600/60+" 分");
 }
 int reportMode=0; final StatsPages stats=new StatsPages(this);
 final SimpleDateFormat reportDate=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);
 String date(Calendar c){return reportDate.format(c.getTime());}
 Calendar midnight(){Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c;}
 Calendar parseDay(String s){Calendar c=midnight();try{c.setTime(reportDate.parse(s));}catch(Exception ignored){}return c;}
 TextView reportTitle(String title,int color){TextView t=label(title,17,dark?color:ink);t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));t.setPadding(0,0,0,dp(13));return t;}
 TextView statIcon(String s,int color){TextView t=label(s,18,dark?color:ink);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setTypeface(null,1);int tint=androidx.core.graphics.ColorUtils.blendARGB(cardColor,color,dark?.18f:.20f);t.setBackground(shape(tint,10));return t;}
 LinearLayout miniStat(String icon,String title,String value,int color){LinearLayout card=cardPanel();LinearLayout r=row();r.addView(statIcon(icon,color),dp(29),dp(29));TextView caption=label(title,13,muted);caption.setPadding(dp(8),0,0,0);r.addView(caption,weight());card.addView(r);TextView big=label(value,23,ink);big.setTypeface(null,1);big.setPadding(0,dp(13),0,0);card.addView(big);return card;}
 void statPair(LinearLayout parent,LinearLayout a,LinearLayout b){LinearLayout row=row();LinearLayout.LayoutParams p1=new LinearLayout.LayoutParams(0,-1,1);p1.rightMargin=dp(6);LinearLayout.LayoutParams p2=new LinearLayout.LayoutParams(0,-1,1);p2.leftMargin=dp(6);row.addView(a,p1);row.addView(b,p2);parent.addView(row,cardParams());}
 void bar(LinearLayout box,float amount,int color){FrameLayout track=new FrameLayout(this);track.setBackground(shape(surface,12));View fill=new View(this);fill.setBackground(shape(color,12));track.addView(fill,new FrameLayout.LayoutParams(0,-1));track.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{int width=Math.round((r-l)*Math.max(0f,Math.min(1f,amount)));if(fill.getLayoutParams().width!=width){fill.getLayoutParams().width=width;fill.requestLayout();}});LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(8));params.topMargin=dp(8);params.bottomMargin=dp(12);box.addView(track,params);}
 void insight(LinearLayout box,String glyph,String title,String hint,String value,int color){LinearLayout r=row();r.setPadding(0,dp(11),0,dp(11));r.addView(statIcon(glyph,color),dp(35),dp(35));LinearLayout desc=vertical();desc.setPadding(dp(11),0,dp(6),0);desc.addView(label(title,15,ink));if(!hint.isEmpty()){TextView h=label(hint,11,muted);h.setPadding(0,dp(3),0,0);desc.addView(h);}r.addView(desc,weight());TextView answer=label(value,16,ink);answer.setTypeface(null,1);answer.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);r.addView(answer);box.addView(r);}
 class TrendGraph extends View{
  long[] values;String[] labels;android.graphics.Paint paint=new android.graphics.Paint(3);int selected=-1;TextView detail;long top;
  TrendGraph(long[] vals,String[] labs,TextView out){super(MainActivity.this);values=vals;labels=labs;detail=out;long max=0;for(long v:vals)max=Math.max(max,v);long minutes=Math.max(4,(max+59)/60);long step=minutes<=20?5:minutes<=60?15:minutes<=120?30:minutes<=480?60:120;top=((minutes+4*step-1)/(4*step))*4*step*60;setContentDescription("阅读时长柱状图，点击查看日期详情");}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float left=dp(43),right=getWidth()-dp(7),t=dp(12),b=getHeight()-dp(28),w=(right-left)/Math.max(1,values.length);paint.setTypeface(android.graphics.Typeface.DEFAULT);paint.setTextSize(dp(10));paint.setStrokeWidth(dp(1));
   for(int i=0;i<=4;i++){float y=b-(b-t)*i/4f;paint.setColor(surface);c.drawLine(left,y,right,y,paint);paint.setColor(muted);paint.setTextAlign(android.graphics.Paint.Align.RIGHT);long m=top*i/4/60;c.drawText(m>=120?String.format(Locale.ROOT,"%.1fh",m/60f):m+"m",left-dp(5),y+dp(3),paint);}
   for(int i=0;i<values.length;i++){float center=left+w*(i+.5f),height=Math.max(dp(3),(b-t)*(float)values[i]/top),width=Math.min(dp(18),Math.max(dp(3),w*.58f));paint.setColor(selected==i?0xffb1c9ff:values[i]>0?accent:surface);c.drawRoundRect(center-width/2,b-height,center+width/2,b,dp(4),dp(4),paint);if(i==0||i==values.length-1||i%Math.max(1,(values.length-1)/4)==0){paint.setColor(i==selected?accent:muted);paint.setTextAlign(android.graphics.Paint.Align.CENTER);c.drawText(labels[i],center,b+dp(18),paint);}}
  }
  @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==android.view.MotionEvent.ACTION_DOWN){return true;}if(e.getAction()==android.view.MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(false);float left=dp(43),right=getWidth()-dp(7);selected=Math.max(0,Math.min(values.length-1,(int)((e.getX()-left)/(right-left)*values.length)));detail.setText(labels[selected]+"  ·  "+duration(values[selected]));invalidate();performClick();return true;}if(e.getAction()==android.view.MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);return true;}
  @Override public boolean performClick(){super.performClick();return true;}
 }
 void report(){
  if(stats.page!=0){stats.render();return;}
  LinearLayout v=scrollBody();Map<String,Long> days=new TreeMap<>();List<Book> books=new ArrayList<>();long total=0;for(Book b:store.books){total+=b.seconds;if(b.seconds>0)books.add(b);Iterator<String> keys=b.days.keys();while(keys.hasNext()){String k=keys.next();long n=b.days.optLong(k);if(n>0)days.put(k,days.getOrDefault(k,0L)+n);}}
  Calendar today=midnight(),first=days.isEmpty()?midnight():parseDay(days.keySet().iterator().next());String todayKey=date(today);
  LinearLayout header=row();TextView dateTitle=label(new SimpleDateFormat("M月d日 EEEE",Locale.CHINA).format(today.getTime()),13,muted);header.addView(dateTitle,weight());header.addView(action("阅读记忆  ›",()->stats.open(1)));header.addView(action("日志  ›",()->stats.open(2)));v.addView(header);
  LinearLayout segmented=row();segmented.setBackground(shape(surface,26));segmented.setPadding(dp(4),dp(4),dp(4),dp(4));String[] modes={"总览","周","月","年"};for(int i=0;i<4;i++){final int idx=i;TextView chip=label(modes[i],15,reportMode==i?ink:muted);chip.setGravity(Gravity.CENTER);chip.setTypeface(null,reportMode==i?1:0);if(reportMode==i)chip.setBackground(shape(cardColor,24));chip.setOnClickListener(w->{reportMode=idx;refreshTab();});segmented.addView(chip,new LinearLayout.LayoutParams(0,dp(42),1));}v.addView(segmented,-1,-2);
  Calendar from=(Calendar)today.clone();if(reportMode==0)from=(Calendar)first.clone();else if(reportMode==1)from.add(Calendar.DATE,-6);else if(reportMode==2)from.add(Calendar.DATE,-29);else{from.set(Calendar.DAY_OF_MONTH,1);from.add(Calendar.MONTH,-11);}
  long selectedTotal=reportMode==0?total:0,work=0,weekend=0;int dayCount=0,activeDays=0,weekdayCount=0,weekendCount=0;Calendar cursor=(Calendar)from.clone();String fromKey=date(from);int readBooks=0;Map<Book,Long> bookSeconds=new HashMap<>();
  for(Book b:books){long n=0;if(reportMode==0)n=b.seconds;else{Iterator<String> keys=b.days.keys();while(keys.hasNext()){String k=keys.next();if(k.compareTo(fromKey)>=0&&k.compareTo(todayKey)<=0)n+=b.days.optLong(k);}}if(n>0){readBooks++;bookSeconds.put(b,n);}}
  while(!cursor.after(today)&&dayCount<37000){long n=days.getOrDefault(date(cursor),0L);if(reportMode!=0)selectedTotal+=n;if(n>0)activeDays++;dayCount++;int wd=cursor.get(Calendar.DAY_OF_WEEK);if(wd==Calendar.SATURDAY||wd==Calendar.SUNDAY){weekend+=n;weekendCount++;}else{work+=n;weekdayCount++;}cursor.add(Calendar.DATE,1);}
  int streak=0,longest=0,run=0,goal=0;long peak=0;String peakDay="";cursor=(Calendar)first.clone();int guard=0;while(!cursor.after(today)&&guard++<37000){String key=date(cursor);long n=days.getOrDefault(key,0L);if(n>=1800){goal++;run++;longest=Math.max(longest,run);}else run=0;if(n>peak){peak=n;peakDay=key;}cursor.add(Calendar.DATE,1);}
  cursor=(Calendar)today.clone();if(days.getOrDefault(todayKey,0L)<1800)cursor.add(Calendar.DATE,-1);while(days.getOrDefault(date(cursor),0L)>=1800){streak++;cursor.add(Calendar.DATE,-1);}
  LinearLayout overview=cardPanel();v.addView(overview,cardParams());overview.addView(reportTitle("◴  本期概览",accent));overview.addView(label("总时长",13,muted));TextView big=label(duration(selectedTotal),34,ink);big.setTypeface(null,1);big.setPadding(0,dp(5),0,dp(7));overview.addView(big);overview.addView(label("自 "+new SimpleDateFormat("M月d日",Locale.CHINA).format(from.getTime())+" 起",13,muted));
  int bins=reportMode==1?7:reportMode==3?12:30;long[] vals=new long[bins];String[] labs=new String[bins];Calendar chartStart=(Calendar)today.clone();if(reportMode==3){chartStart.set(Calendar.DAY_OF_MONTH,1);chartStart.add(Calendar.MONTH,-11);}else chartStart.add(Calendar.DATE,1-bins);
  for(int i=0;i<bins;i++){labs[i]=new SimpleDateFormat(reportMode==3?"M月":"d日",Locale.CHINA).format(chartStart.getTime());if(reportMode==3){String month=date(chartStart).substring(0,7);for(Map.Entry<String,Long> e:days.entrySet())if(e.getKey().startsWith(month))vals[i]+=e.getValue();chartStart.add(Calendar.MONTH,1);}else{vals[i]=days.getOrDefault(date(chartStart),0L);chartStart.add(Calendar.DATE,1);}}
  TextView chartTitle=label(reportMode==3?"最近 12 个月":reportMode==1?"最近 7 天":"最近 30 天",14,muted);chartTitle.setPadding(0,dp(18),0,0);overview.addView(chartTitle);long avg=selectedTotal/Math.max(1,dayCount);TextView detail=label("日均 "+duration(avg)+"  ·  点击柱状图查看详情",12,muted);detail.setPadding(0,dp(9),0,0);overview.addView(new TrendGraph(vals,labs,detail),-1,dp(180));overview.addView(detail);
  statPair(v,miniStat("▥","读过本数",readBooks+" 本",0xffd8b274),miniStat("✓","活跃天数",activeDays+" 天",0xff89c3ab));statPair(v,miniStat("◴","日均时长",duration(avg),0xff96b4ff),miniStat("ϟ","当前连续",streak+" 天",0xffca91a5));
  LinearLayout habits=cardPanel();v.addView(habits,cardParams());habits.addView(reportTitle("◉  阅读习惯",0xffa3a7db));long wa=work/Math.max(1,weekdayCount),we=weekend/Math.max(1,weekendCount),largest=Math.max(1,Math.max(wa,we));LinearLayout hr=row();hr.addView(label("工作日日均",14,muted),weight());hr.addView(label(duration(wa),15,ink));habits.addView(hr);bar(habits,(float)wa/largest,0xff80b9c7);LinearLayout wr=row();wr.addView(label("周末日均",14,muted),weight());wr.addView(label(duration(we),15,ink));habits.addView(wr);bar(habits,(float)we/largest,0xffa3a7db);
  LinearLayout ranked=cardPanel();v.addView(ranked,cardParams());ranked.addView(reportTitle("▥  最常阅读的书籍",0xffaba8d6));books.sort((a,b)->Long.compare(bookSeconds.getOrDefault(b,0L),bookSeconds.getOrDefault(a,0L)));int rank=0;long denom=Math.max(1,selectedTotal);if(bookSeconds.isEmpty())ranked.addView(label("开始阅读后，这里会显示书籍排行。",13,muted));
  for(Book b:books){long n=bookSeconds.getOrDefault(b,0L);if(n==0)continue;LinearLayout r=row();r.setPadding(0,dp(9),0,dp(9));TextView number=label(""+(++rank),17,accent);number.setGravity(Gravity.CENTER);r.addView(number,dp(25),dp(72));Jacket cover=new Jacket(this);r.addView(cover,dp(42),-2);LinearLayout meta=vertical();meta.setPadding(dp(12),0,0,0);TextView title=label(b.title,15,ink);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);meta.addView(title);bar(meta,Math.min(1f,(float)n/denom),accent);meta.addView(label(duration(n)+"  ·  "+Math.round(100f*n/denom)+"% 时长",12,muted));r.addView(meta,weight());bindBook(r,cover,b);ranked.addView(r);}
  LinearLayout highlights=cardPanel();v.addView(highlights,cardParams());highlights.addView(reportTitle("ϟ  阅读亮点",0xffd8b274));insight(highlights,"ϟ","当前连续","每天阅读满 30 分钟",streak+" 天",0xffca91a5);insight(highlights,"∿","最长连续","历史最佳",longest+" 天",0xffaba8d6);insight(highlights,"☀","最高阅读日",peakDay.isEmpty()?"暂无":peakDay,duration(peak),0xffd8b274);insight(highlights,"✓","达标天数","累计满 30 分钟的日期",goal+" 天",0xff89c3ab);
 }
 void readingLog(Map<String,Long> days){ArrayList<String> dateList=new ArrayList<>(days.keySet());Collections.sort(dateList,Collections.reverseOrder());StringBuilder log=new StringBuilder();for(String day:dateList){if(log.length()>9000)break;log.append(day).append("    ").append(duration(days.getOrDefault(day,0L))).append("\n");}new MaterialAlertDialogBuilder(this).setTitle("阅读记忆").setMessage(log.length()==0?"暂无阅读记录":log.toString()).setPositiveButton("完成",null).show();} LinearLayout cardPanel(){LinearLayout box=vertical();box.setBackground(panelShape(cardColor,24));box.setPadding(dp(16),dp(17),dp(16),dp(17));return box;}
 LinearLayout.LayoutParams cardParams(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(14);return p;}
 TextView sectionTitle(String title){TextView h=label(title,18,ink);h.setTypeface(null,1);h.setPadding(0,0,0,dp(10));return h;}
 void settingRow(LinearLayout box,String title,String hint,Runnable fn){LinearLayout line=row();line.setPadding(0,dp(10),0,dp(10));line.setBackground(touchShape(0x00000000,18));int iconId=title.equals("WebDAV")?R.drawable.cloud:title.equals("同步书架")?R.drawable.sync:(title.equals("全部离线缓存")||title.equals("检查更新"))?R.drawable.download:R.drawable.palette;ImageView glyph=new ImageView(this);glyph.setImageResource(iconId);glyph.setColorFilter(green);glyph.setPadding(dp(8),dp(8),dp(8),dp(8));glyph.setBackground(shape(surface,12));LinearLayout.LayoutParams glyphParams=new LinearLayout.LayoutParams(dp(36),dp(36));glyphParams.rightMargin=dp(12);line.addView(glyph,glyphParams);LinearLayout text=vertical();TextView headline=label(title,15,ink);headline.setTypeface(null,1);text.addView(headline);if(!hint.isEmpty()){TextView sub=label(hint,12,muted);sub.setPadding(0,dp(4),0,0);text.addView(sub);}line.addView(text,weight());TextView arrow=label("›",24,green);arrow.setGravity(Gravity.CENTER);line.addView(arrow,dp(30),dp(44));line.setOnClickListener(x->{if(!busy)fn.run();});box.addView(line);}
 void settings(){LinearLayout v=scrollBody();LinearLayout updateCard=cardPanel();settingRow(updateCard,"检查更新","当前版本 "+AboutActivity.version(this)+" · 查看 GitHub 新版",()->ReleaseUpdater.check(this,"PageSpace",true));v.addView(updateCard,cardParams());LinearLayout profile=cardPanel(),line=row();line.addView(avatar(65,this::avatarMenu),dp(65),dp(65));LinearLayout names=vertical();names.setPadding(dp(14),0,dp(6),0);TextView name=label(profileName(),21,ink);name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);name.setTypeface(null,1);names.addView(name);TextView hint=label("点击修改昵称",13,muted);hint.setPadding(0,dp(4),0,0);names.addView(hint);names.setOnClickListener(w->editName());line.addView(names,weight());TextView arrow=action("›",this::editName);line.addView(arrow,dp(35),dp(48));profile.addView(line);profile.addView(action("更换头像",this::avatarMenu));v.addView(profile,cardParams());
  LinearLayout reading=cardPanel();reading.addView(sectionTitle("阅读体验"));TextView info=label("横向翻页",17,green);info.setTypeface(null,1);reading.addView(info);TextView desc=label("左右滑动或轻触两侧翻页 · 自动跨章节\n阅读中点 Aa 可调整字号、行距和页边距。",13,muted);desc.setPadding(0,dp(7),0,dp(4));reading.addView(desc);settingRow(reading,"摘录整理","划线、笔记和书签",this::excerptsDialog);v.addView(reading,cardParams());
  LinearLayout cloud=cardPanel();cloud.addView(sectionTitle("云端书库"));settingRow(cloud,"浏览云端目录","查看分类文件夹、管理及导出书籍",this.cloud::open);settingRow(cloud,"WebDAV",dav!=null?(syncFailed?"账号已保存 · 同步未完成":"账号已保存 · 自动重连"):savedUnavailable?"已保存记录无法恢复 · 重新输入一次":"尚未连接",this::connect);settingRow(cloud,"同步书架","刷新云端书籍及待同步内容",()->sync(true));settingRow(cloud,"全部离线缓存","提前下载书籍，离线也能阅读",this::cacheAll);settingRow(cloud,"自动离线缓存","已开启 · 读过的云书保留至主动清理",this::cacheManager);settingRow(cloud,"管理离线缓存",cacheInfo(),this::cacheManager);androidx.appcompat.widget.SwitchCompat ps=new androidx.appcompat.widget.SwitchCompat(this);ps.setText("跨设备阅读进度");ps.setTextColor(ink);ps.setChecked(ProgressSync.enabled(this));ps.setOnCheckedChangeListener((button,value)->{if(value){new MaterialAlertDialogBuilder(this).setTitle("启用进度同步？").setMessage("会在已设置的 WebDAV 书库下创建独立的 .pagespace-progress 文件夹，仅同步已上传书籍的阅读位置。不会上传划线、笔记、书名、统计或改写书籍。").setNegativeButton("取消",(d,w)->{ps.setOnCheckedChangeListener(null);ps.setChecked(false);render();}).setPositiveButton("启用",(d,w)->{getSharedPreferences("reading",0).edit().putBoolean("progressSync",true).apply();syncProgress(true);}).show();}else getSharedPreferences("reading",0).edit().putBoolean("progressSync",false).apply();});cloud.addView(ps);settingRow(cloud,"立即同步阅读进度","按最近更新时间合并位置",()->syncProgress(true));v.addView(cloud,cardParams());
  LinearLayout covers=cardPanel();covers.addView(sectionTitle("封面与外观"));settingRow(covers,"外观主题",dark?"深色界面":"浅色界面",this::appearance);androidx.appcompat.widget.SwitchCompat sw=new androidx.appcompat.widget.SwitchCompat(this);sw.setText("Wi-Fi 自动获取封面");sw.setTextColor(ink);sw.setChecked(getPreferences(0).getBoolean("jackets",true));sw.setOnCheckedChangeListener((b,val)->getPreferences(0).edit().putBoolean("jackets",val).apply());covers.addView(sw);TextView h=label("仅在非计费网络下提取云端封面，每本最多 16 MB。可在外观主题切换。",12,muted);h.setPadding(0,dp(8),0,0);covers.addView(h);v.addView(covers,cardParams());
  LinearLayout aboutCard=cardPanel();settingRow(aboutCard,"关于页间","版本 "+AboutActivity.version(this)+" · 开发者与更新",()->startActivity(new Intent(this,AboutActivity.class)));v.addView(aboutCard,cardParams());
  TextView version=label("页间 · "+AboutActivity.version(this),12,muted);version.setGravity(Gravity.CENTER);version.setPadding(0,dp(22),0,dp(14));v.addView(version);
 } void appearance(){String[] names={"深色","浅色","跟随系统"};int[] modes={androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES,androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO,androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM};int current=getSharedPreferences("appearance",0).getInt("mode",modes[0]);int ix=current==modes[1]?1:current==modes[2]?2:0;new MaterialAlertDialogBuilder(this).setTitle("外观主题").setSingleChoiceItems(names,ix,(d,w)->{getSharedPreferences("appearance",0).edit().putInt("mode",modes[w]).apply();d.dismiss();getDelegate().setLocalNightMode(modes[w]);}).setNegativeButton("取消",null).show();} void connect(){connect(null);}
 void connect(Runnable after){if(!managementAllowed())return;LinearLayout f=vertical();f.setPadding(dp(20),0,dp(20),0);EditText url=new EditText(this),user=new EditText(this),pass=new EditText(this);url.setHint("WebDAV 文件夹 HTTPS 地址");url.setSingleLine(true);url.setText(getSharedPreferences("dav",0).getString("url","https://stowdrive.com/dav/Books/"));user.setHint("邮箱 / 用户名");user.setText(getSharedPreferences("dav",0).getString("user",""));pass.setInputType(129);pass.setSaveEnabled(false);CredentialsStore.Saved saved=null;try{saved=CredentialsStore.read(this);}catch(Exception ignored){}final CredentialsStore.Saved existing=saved;pass.setHint(existing!=null?"已保存密码 · 留空继续使用":"应用密码");f.addView(url);f.addView(user);f.addView(pass);
 String info=existing!=null?"已加密保存账号和密码。地址和账号不变时无需再次输入密码；修改地址或账号必须重新输入。":savedUnavailable?"本机之前的密码无法解密，请重新输入一次。成功后会加密保存。":"使用应用密码。验证成功后会加密保存，下次自动连接。";
 MaterialAlertDialogBuilder builder=new MaterialAlertDialogBuilder(this).setTitle("WebDAV 账号").setMessage(info).setView(f).setNegativeButton("取消",null).setPositiveButton("保存并连接",null);if(CredentialsStore.hasProfile(this))builder.setNeutralButton("断开",(d,w)->confirmDisconnect());androidx.appcompat.app.AlertDialog dialog=builder.create();dialog.setOnShowListener(v->dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{String u=url.getText().toString().trim(),name=user.getText().toString().trim(),entered=pass.getText().toString();boolean reuse=entered.isEmpty()&&existing!=null&&existing.matches(u,name);if(entered.isEmpty()&&!reuse){pass.setError("请输入应用密码");return;}String password=reuse?existing.password:entered;try{Dav next=new Dav(u,name,password);if(reuse){dav=next;savedUnavailable=false;needSync=true;dialog.dismiss();render();if(after!=null)after.run();else sync(true);return;}dialog.dismiss();job("验证 WebDAV…",()->{try{next.list(next.root);}catch(Exception e){throw new IOException("连接未成功，之前保存的账号密码不变。"+(e.getMessage()==null?"":e.getMessage()));}CredentialsStore.save(this,u,name,password);dav=next;savedUnavailable=false;needSync=true;},()->{if(after!=null)after.run();else sync(false);});}catch(Exception e){message(e.getMessage());}}));dialog.show();}
 void confirmDisconnect(){new MaterialAlertDialogBuilder(this).setTitle("断开 WebDAV？").setMessage("将清除本机加密的账号和密码。云端书籍、已下载书籍、阅读记录都不会删除。下次需要重新登录。").setNegativeButton("取消",null).setPositiveButton("断开",(d,w)->job("清除已保存账号…",()->{CredentialsStore.clear(this);dav=null;savedUnavailable=false;needSync=false;syncFailed=false;},null)).show();}
 /** Read-only scan and individual downloads use separate workers from management jobs. */
 final class CloudWork{
  final Dav account,client;final String title;final long request;final boolean progressOnly;
  volatile boolean cancelled;private boolean mutating;
  CloudWork(Dav a,String t,long r,boolean p){account=a;client=a.fork();title=t;request=r;progressOnly=p;}
  synchronized boolean beginMutation(){if(cancelled||account!=dav)return false;mutating=true;return true;}
  synchronized void endMutation(){mutating=false;}
  synchronized void stop(){cancelled=true;if(!mutating)client.http.dispatcher().cancelAll();}
  boolean current(){return !cancelled&&account==dav&&!Thread.currentThread().isInterrupted();}
 }
 boolean managementAllowed(){if(syncWork==null&&bookWork==null)return true;Toast.makeText(this,"后台云端操作进行中，仍可打开离线书籍；点击状态可停止",Toast.LENGTH_SHORT).show();return false;}
 void refreshCatalog(){if(busy||returning||!foreground)return;try{store=new Store(this);render();}catch(Exception e){Toast.makeText(this,"读取最新书架失败，保留当前书架",Toast.LENGTH_SHORT).show();}}
 void refreshCloudStatus(){
  if(status==null||busy)return;CloudWork download=bookWork,sync=syncWork;status.setOnClickListener(null);progress.setVisibility(View.GONE);
  if(download!=null){status.setText(download.cancelled?"正在停止下载…":"正在下载《"+download.title+"》 · 点击取消");status.setVisibility(View.VISIBLE);progress.setVisibility(View.VISIBLE);status.setOnClickListener(v->{download.stop();refreshCloudStatus();});}
  else if(sync!=null){status.setText(sync.cancelled?"正在停止同步，仍可阅读":"后台同步中 · 离线书籍可直接阅读 · 点击停止");status.setVisibility(View.VISIBLE);progress.setVisibility(View.VISIBLE);status.setOnClickListener(v->{sync.stop();refreshCloudStatus();});}
  else if(syncFailed&&dav!=null){status.setText("同步未完成 · 本地可阅读 · 点击重试");status.setVisibility(View.VISIBLE);status.setOnClickListener(v->sync(true));}
  else if(dav!=null&&!online()){status.setText("当前离线 · 已缓存书籍可直接阅读");status.setVisibility(View.VISIBLE);}
  else status.setVisibility(View.GONE);
 }
 void maybeSync(){if(!foreground||returning||busy||store==null||dav==null||syncWork!=null||!online()||android.os.SystemClock.elapsedRealtime()<nextAutoSync)return;if(needSync)sync(false);else if(needProgressSync&&ProgressSync.enabled(this))syncProgress(false);}
 void syncProgress(boolean interactive){
  if(!ProgressSync.enabled(this)){if(interactive)message("请先启用跨设备阅读进度");return;}
  if(dav==null||!online()){if(interactive)Toast.makeText(this,"当前无法同步，阅读进度保留在本地",Toast.LENGTH_SHORT).show();return;}
  if(syncWork!=null||busy){needProgressSync=true;if(interactive)Toast.makeText(this,"正在后台同步，稍后继续处理进度",Toast.LENGTH_SHORT).show();return;}
  needProgressSync=false;startCloudSync(interactive,true);
 }
 void sync(boolean interactive){
  if(interactive)jackets.failed.clear();if(dav==null){if(interactive)connect();return;}
  if(!online()){needSync=true;refreshCloudStatus();if(interactive)Toast.makeText(this,"当前离线，已缓存书籍仍可阅读",Toast.LENGTH_SHORT).show();return;}
  if(syncWork!=null||busy){if(interactive)Toast.makeText(this,"同步正在后台进行",Toast.LENGTH_SHORT).show();return;}
  if(!interactive&&android.os.SystemClock.elapsedRealtime()<nextAutoSync)return;
  needSync=false;needProgressSync=false;startCloudSync(interactive,false);
 }
 void startCloudSync(boolean interactive,boolean progressOnly){
  CloudWork w=new CloudWork(dav,"",0,progressOnly);syncWork=w;lastSync=android.os.SystemClock.elapsedRealtime();refreshCloudStatus();
  syncExecutor.execute(()->{String error=null;try{synchronized(SYNC_SERIAL){if(!w.current())throw new IOException("已停止同步");
   if(!w.progressOnly){
    List<Dav.Item> items=w.client.scan();if(!w.current())throw new IOException("已停止同步");
    Store snapshot=new Store(getApplicationContext());for(Dav.Item i:items){if(!w.current())throw new IOException("已停止同步");rememberCloudBook(snapshot,w.client,i);}if(w.current())snapshot.save();
    List<String> failed=new ArrayList<>();
    for(Book b:snapshot.books)if(b.movePending&&!b.remote.isEmpty()){
     if(!w.beginMutation())break;try{w.client.moveBook(b);snapshot.save();}catch(Exception e){failed.add(b.title);}finally{w.endMutation();}
    }
    for(Book b:snapshot.books)if(b.pending&&b.offline()){
     if(!w.beginMutation())break;try{w.client.upload(b);snapshot.save();}catch(Exception e){failed.add(b.title);}finally{w.endMutation();}
    }
    if(!failed.isEmpty())throw new IOException("部分云端调整或上传未完成，已保留原有副本");
   }
   if(w.current()&&ProgressSync.enabled(this)){
    // Read again after transfers, never use the original pre-scan reading snapshot.
    if(w.beginMutation())try{ProgressSync.synchronize(this,w.client,new Store(getApplicationContext()));}finally{w.endMutation();}
   }
  }}catch(Exception e){error=e.getMessage()==null?e.toString():e.getMessage();}
  final String err=error;runOnUiThread(()->{
   if(syncWork!=w)return;syncWork=null;if(isFinishing()||isDestroyed())return;
   if(w.account!=dav){refreshCloudStatus();return;}
   if(w.cancelled||err!=null){if(!w.progressOnly)needSync=!w.cancelled;else needProgressSync=!w.cancelled;syncFailed=err!=null&&!w.cancelled;nextAutoSync=android.os.SystemClock.elapsedRealtime()+60000;}
   else{syncFailed=false;nextAutoSync=0;}
   refreshCatalog();refreshCloudStatus();if(interactive&&!w.cancelled&&foreground&&!returning){if(err==null)Toast.makeText(this,"同步完成",Toast.LENGTH_SHORT).show();else Toast.makeText(this,"同步未完成，账号和本地书籍不变",Toast.LENGTH_LONG).show();}
   if(!w.cancelled&&err==null)maybeSync();
  });});
 }
 Book rememberCloudBook(Dav connection,Dav.Item item)throws IOException{if(connection!=dav)throw new IOException("连接已变更");return rememberCloudBook(store,connection,item);} static Book rememberCloudBook(Store store,Dav connection,Dav.Item item)throws IOException{if(item.folder||!connection.safe(item.url)||Dav.format(item.name)==null||item.url.encodedPath().endsWith("/"))throw new IOException("无效云端书籍");Book old=store.remote(item.url.toString());if(old!=null)return old;String id=Book.hash(item.url.toString());if(store.find(id)!=null)id=UUID.randomUUID().toString().replace("-","");Book b=new Book(id,item.name.substring(0,item.name.lastIndexOf('.')),Dav.format(item.name));b.remote=item.url.toString();List<String> path=Dav.parts(item.url),root= Dav.parts(connection.root);if(path.size()>=root.size()+3){b.categoryCountry=BookMetadata.segment(path.get(root.size()),"待分类");b.categoryAuthor=BookMetadata.segment(path.get(root.size()+1),"未知作者");}store.books.add(b);return b;}
 void exportBook(Book b){if(!b.offline()){if(dav==null||!online()){message("这本书尚未缓存，请联网后再导出原文件。");return;}new MaterialAlertDialogBuilder(this).setTitle("导出原文件").setMessage("先完整下载这本书作为离线缓存，再选择保存位置。云端原文件和阅读记录不变。缓存可在设置中清理。").setNegativeButton("取消",null).setPositiveButton("下载并导出",(d,w)->{Dav c=dav;job("准备原文件…",()->{c.download(b,store);b.autoCache=true;store.metadata(b);store.save();},()->exportBook(b));}).show();return;}exportBookId=b.id;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(b.format.equals("epub")?"application/epub+zip":"application/pdf");String name=b.title.replaceAll("[/\\\\:*?\"<>|\\p{Cntrl}]","_").trim();if(name.isEmpty())name="书籍";if(name.length()>120)name=name.substring(0,120);i.putExtra(Intent.EXTRA_TITLE,name+"."+b.format);try{startActivityForResult(i,EXPORT_BOOK);}catch(ActivityNotFoundException e){exportBookId=null;message("系统文件选择器不可用");}}
 void exportResult(int result,Intent data){String id=exportBookId;exportBookId=null;if(result!=RESULT_OK||data==null||data.getData()==null||id==null)return;Book b=store.find(id);if(b==null||!b.offline()){message("原文件不存在，未导出");return;}Uri uri=data.getData();job("导出原文件…",()->{File source=store.bookFile(b);if(!source.isFile()||!source.getCanonicalFile().equals(new File(b.file).getCanonicalFile()))throw new IOException("原文件路径无效");try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("无法写入所选位置");long n=Store.copy(in,out,OfflineCache.MAX);out.flush();if(n!=source.length())throw new IOException("原文件未完整写入");}},()->message("已导出原文件"),err->message("导出未完成，请检查所选位置的文件后重试。原书不变。"));}
 void pickFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(i,FOLDER);} void collectFolder(Uri tree,String parent,ArrayList<Uri> list,int depth)throws IOException{if(depth>32||list.size()>=2000)return;Uri children=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent);String[] cols={android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE};try(Cursor c=getContentResolver().query(children,cols,null,null,null)){if(c==null)return;while(c.moveToNext()&&list.size()<2000){String id=c.getString(0),name=c.getString(1),mime=c.getString(2);if(android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(mime))collectFolder(tree,id,list,depth+1);else if(name!=null&&Dav.format(name)!=null)list.add(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,id));}}} void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/epub+zip","application/pdf","application/octet-stream"});startActivityForResult(i,PICK);}
 String filename(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}return null;}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT_BOOK){exportResult(result,data);return;}if(request==StatsPages.EXPORT){stats.exportResult(result,data);return;}if(request==AVATAR){if(result==RESULT_OK&&data!=null&&data.getData()!=null)saveAvatar(data.getData());return;}
 if(request==FOLDER){if(result!=RESULT_OK||data==null||data.getData()==null||busy)return;Uri tree=data.getData();job("导入文件夹书籍…",()->{ArrayList<Uri> uris=new ArrayList<>();collectFolder(tree,android.provider.DocumentsContract.getTreeDocumentId(tree),uris,0);importFiles(uris);},this::reviewImported);return;} if(request==FRONT){
  if(result!=RESULT_OK||data==null||data.getData()==null||pickedId==null)return;
  String id=pickedId;pickedId=null;Uri uri=data.getData();
  job("更新封面…",()->{try(InputStream in=getContentResolver().openInputStream(uri)){
   if(in==null)throw new IOException("无法读取图片");android.graphics.Bitmap bmp=Jackets.decode(in);
   if(bmp==null)throw new IOException("请选择清晰的 JPG 或 PNG 图片");
   synchronized(jackets.locks[id.hashCode()&3]){
    File file=new File(store.root,id+".front.jpg"),tmp=File.createTempFile("image",".tmp",store.root);
    try{try(OutputStream out=new FileOutputStream(tmp)){if(!bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,94,out))throw new IOException("保存失败");}
    if(!tmp.renameTo(file))throw new IOException("保存失败");jackets.cache.put(id,bmp);}finally{tmp.delete();}
   }
  }},null);return;
 }if(request!=PICK||result!=RESULT_OK||data==null||busy)return;ArrayList<Uri> uris=new ArrayList<>();if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());else if(data.getData()!=null)uris.add(data.getData());job("导入书籍…",()->importFiles(uris),this::reviewImported);} void importFiles(ArrayList<Uri> uris)throws Exception{justImported.clear();int imported=0;for(Uri u:uris){String n=filename(u);if(n==null||Dav.format(n)==null)continue;Book b=new Book(UUID.randomUUID().toString().replace("-",""),n.substring(0,n.lastIndexOf('.')),Dav.format(n));try(InputStream in=getContentResolver().openInputStream(u)){if(in==null)continue;store.cache(b,in);}store.metadata(b);Dav.suggestCategory(b,n);b.pending=false;store.books.add(0,b);justImported.add(b);store.save();imported++;}if(imported==0)throw new IOException("请选择 EPUB 或 PDF 文件");}
 EditText categoryField(String hint,String value){EditText field=new EditText(this);field.setTextSize(14);field.setSingleLine(true);field.setHint(hint);field.setText(value);field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});return field;}
 void reviewImported(){if(justImported.isEmpty()||isFinishing())return;ArrayList<Book> books=new ArrayList<>(justImported);justImported.clear();ScrollView sc=new ScrollView(this);LinearLayout box=vertical();box.setPadding(dp(20),dp(8),dp(20),dp(8));sc.addView(box);TextView info=text("建议按「国家／作者」目录同步。译本按原作者分类；不明确的分类可在这里修改。",13);box.addView(info);
  ArrayList<EditText> countries=new ArrayList<>(),authors=new ArrayList<>();int show=Math.min(20,books.size());
  for(int i=0;i<show;i++){Book b=books.get(i);TextView title=text(b.title,14);title.setTypeface(null,1);title.setPadding(0,dp(12),0,dp(4));title.setMaxLines(2);box.addView(title);LinearLayout line=row();EditText country=categoryField("国家",b.categoryCountry),author=categoryField("作者",b.categoryAuthor);countries.add(country);authors.add(author);line.addView(country,new LinearLayout.LayoutParams(0,dp(51),1));line.addView(author,new LinearLayout.LayoutParams(0,dp(51),1));box.addView(line);}
  if(books.size()>show){TextView more=text("另 "+(books.size()-show)+" 本使用自动建议分类。",13);more.setPadding(0,dp(10),0,0);box.addView(more);}
  new MaterialAlertDialogBuilder(this).setTitle("导入分类 · "+books.size()+" 本").setView(sc).setNegativeButton("仅保留本地",(d,w)->{}).setPositiveButton(dav==null?"确认分类，连接后同步":"确认并同步",(d,w)->{for(int i=0;i<books.size();i++){Book b=books.get(i);if(i<show){b.categoryCountry=Dav.groupName(countries.get(i).getText().toString(),"待分类");b.categoryAuthor=Dav.groupName(authors.get(i).getText().toString(),"未知作者");}b.pending=true;}try{store.save();render();if(dav!=null)sync(false);}catch(Exception e){message(e.getMessage());}}).show();
 }
 void editCloudCategory(Book b,boolean uploadNow){if(!managementAllowed())return;if(!b.remote.isEmpty()){message("已同步的书籍不会自动移动，避免改变原云端路径。");return;}if(!b.offline()){message("找不到本地书籍");return;}if(b.categoryAuthor.isEmpty())b.categoryAuthor=BookMetadata.segment(BookMetadata.preferredAuthor(b.author),"未知作者");if(b.categoryCountry.isEmpty())b.categoryCountry=BookMetadata.countryOf(b.categoryAuthor);LinearLayout box=vertical();box.setPadding(dp(20),dp(7),dp(20),dp(7));EditText country=categoryField("国家",b.categoryCountry),author=categoryField("作者",b.categoryAuthor);box.addView(country);box.addView(author);TextView help=text("确认后使用国家／作者目录。已存在的分类目录会复用。",13);box.addView(help);new MaterialAlertDialogBuilder(this).setTitle(uploadNow?"上传并分类":"修改云端分类").setView(box).setNegativeButton("取消",null).setPositiveButton(uploadNow?"开始上传":"保存",(d,w)->{b.categoryCountry=Dav.groupName(country.getText().toString(),"待分类");b.categoryAuthor=Dav.groupName(author.getText().toString(),"未知作者");if(uploadNow)b.pending=true;try{store.save();render();if(uploadNow){if(dav==null)connect();else sync(true);}}catch(Exception e){message(e.getMessage());}}).show();} void open(Book b){
  if(b==null)return;
  if(b.offline()){launch(b);return;} // No DAV, executor, or synchronization gate for complete local files.
  if(dav==null){message("尚未缓存，请先连接 WebDAV。");return;}
  if(!online()){message("当前离线，这本书尚未缓存。联网打开一次即可离线阅读。");return;}
  if(bookWork!=null){Toast.makeText(this,"正在下载一本书，点击状态可取消；本地书籍仍可阅读",Toast.LENGTH_SHORT).show();return;}
  CloudWork w=new CloudWork(dav,b.title,++openSerial,false);bookWork=w;String id=b.id;refreshCloudStatus();
  downloadExecutor.execute(()->{String error=null;boolean complete=false;try{
   Store local=new Store(getApplicationContext());Book target=local.find(id);if(target==null)throw new IOException("书籍已移除");
   if(!target.offline()){
    if(!w.current())throw new IOException("已取消");w.client.download(target,local);
    target.autoCache=true;local.metadata(target);local.save();
   }
   complete=target.offline();
  }catch(Exception e){error=e.getMessage()==null?e.toString():e.getMessage();}
  final String err=error;final boolean ready=complete;runOnUiThread(()->{
   if(bookWork!=w)return;bookWork=null;if(isFinishing()||isDestroyed())return;
   refreshCatalog();refreshCloudStatus();if(w.cancelled||w.account!=dav)return;
   if(ready&&w.request==openSerial&&foreground&&!returning){Book result=store.find(id);if(result!=null&&result.offline())launch(result);}
   else if(err!=null&&foreground&&!returning&&w.request==openSerial)Toast.makeText(this,"下载未完成，可点击书籍重试",Toast.LENGTH_LONG).show();
  });});
 }
 void launch(Book b){openSerial++;returning=true;Intent i=new Intent(this,ReaderActivity.class).putExtra("id",b.id);if(b.id.equals(nextMarkBook)&&!nextMark.isEmpty())i.putExtra("mark",nextMark);nextMark="";nextMarkBook="";startActivity(i);}
 void keepOffline(Book b){if(!managementAllowed())return;
  if(b.offline()){if(b.autoCache){job("保留离线书籍…",()->{b.autoCache=false;store.save();},()->message("已设为手动离线保留，不会随自动缓存清理。"));}else message("已离线保留");return;}
  if(dav==null){message("请先连接 WebDAV");return;}
  if(!online()){message("当前离线，联网后可下载书籍。");return;}
  job("缓存书籍…",()->{dav.download(b,store);b.autoCache=false;store.metadata(b);store.save();},null);
 }
 void cacheAll(){if(!managementAllowed())return;if(dav==null){message("请先连接 WebDAV");return;}new MaterialAlertDialogBuilder(this).setTitle("离线保留全部书籍").setMessage("这会下载未缓存书籍，并将已自动缓存的书籍设为手动保留。需要较多存储空间。").setNegativeButton("取消",null).setPositiveButton("下载并保留",(d,w)->job("缓存全部书籍…",()->{for(Book b:store.books){if(!b.offline()&&!b.remote.isEmpty()){dav.download(b,store);store.metadata(b);}if(b.offline()){b.autoCache=false;store.save();}}},null)).show();}
 String cacheInfo(){int count=0;long size=0;for(Book b:store.books)if(store.clearable(b)){count++;size+=store.cacheSize(b);}return count+" 本 · "+android.text.format.Formatter.formatFileSize(this,size);}
 void cacheManager(){if(!managementAllowed())return;
  ArrayList<Book> items=new ArrayList<>();for(Book b:store.books)if(store.clearable(b))items.add(b);
  if(items.isEmpty()){message("阅读云端书籍时会自动完整缓存，可离线阅读。缓存不会自动淘汰；历史版本的离线副本和手动保留的书籍不在此清理范围。当前没有可清理的自动缓存。");return;}
  String[] labels=new String[items.size()];for(int i=0;i<items.size();i++){Book b=items.get(i);labels[i]=b.title+"  ·  "+android.text.format.Formatter.formatFileSize(this,store.cacheSize(b));}
  new MaterialAlertDialogBuilder(this).setTitle("离线自动缓存 · "+cacheInfo()).setItems(labels,(d,w)->cacheActions(items.get(w))).setNegativeButton("关闭",null).setNeutralButton("全部清理",(d,w)->confirmCacheClear(items)).show();
 }
 void cacheActions(Book b){new MaterialAlertDialogBuilder(this).setTitle(b.title).setItems(new String[]{"手动保留离线","仅清理此缓存"},(d,w)->{if(w==0)keepOffline(b);else confirmCacheClear(Collections.singletonList(b));}).setNegativeButton("取消",null).show();}
 void confirmCacheClear(List<Book> items){
  new MaterialAlertDialogBuilder(this).setTitle("清理自动缓存？").setMessage("仅清理所选 "+items.size()+" 本云端书籍的本地自动缓存。保留云端原书、书籍信息、阅读进度、统计和手动下载的书籍。联网打开时会再次自动缓存。").setNegativeButton("取消",null).setPositiveButton("清理",(d,w)->job("清理离线缓存…",()->{for(Book b:items){if(store.clearable(b)){synchronized(jackets.locks[b.id.hashCode()&3]){store.clearAutomatic(b);}}}},null)).show();
 }
 @Override protected void onSaveInstanceState(Bundle out){out.putString("front",pickedId);out.putString("exportBook",exportBookId);super.onSaveInstanceState(out);}
 void bookActions(Book b){if(!managementAllowed())return;new MaterialAlertDialogBuilder(this).setTitle(b.title).setItems(new String[]{"阅读","编辑书籍信息","缓存到手机","上传到云端","更换封面","恢复自动封面","删除书籍…","修改云端分类","设置合集","导出原文件"},(d,w)->{
  if(w==9){exportBook(b);return;}if(w==8){changeCollection(b);return;}if(w==1){editBookInfo(b);return;}if(w==7){editBookInfo(b);return;}if(w==6){deleteOptions(b);return;}
  if(w==4){pickedId=b.id;Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.setType("image/*");intent.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(intent,FRONT);return;}
  if(w==5){job("恢复封面…",()->{synchronized(jackets.locks[b.id.hashCode()&3]){new File(store.root,b.id+".front.jpg").delete();jackets.cache.remove(b.id);jackets.failed.clear();}},null);return;}
  if(w==0)open(b);else if(w==2){keepOffline(b);}else if(w==3){if(!b.remote.isEmpty()){if(b.movePending)sync(true);else message("此书已同步或来自云端");}else editCloudCategory(b,true);}
 }).show();}
 EditText infoInput(LinearLayout box,String label,String value,int limit){TextView heading=text(label,13);heading.setPadding(0,dp(12),0,0);box.addView(heading);EditText f=new EditText(this);f.setTextSize(16);f.setSingleLine(true);f.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});f.setText(value);box.addView(f,-1,dp(48));return f;}
 void editBookInfo(Book b){if(!managementAllowed())return;
  if(busy)return;boolean cloud=!b.remote.isEmpty();String authorDefault=b.author,countryDefault=b.categoryCountry;
  if(cloud&&dav!=null)try{okhttp3.HttpUrl remote=okhttp3.HttpUrl.get(b.remote);List<String> path=Dav.parts(remote),prefix=Dav.parts(dav.root);if(dav.safe(remote)&&path.size()>=prefix.size()+3){if(countryDefault.isEmpty())countryDefault=path.get(prefix.size());if(authorDefault.isEmpty())authorDefault=path.get(path.size()-2);}}catch(Exception ignored){}
  if(authorDefault.isEmpty()&&!b.categoryAuthor.isEmpty()&&!b.categoryAuthor.equals(BookMetadata.UNKNOWN_AUTHOR))authorDefault=b.categoryAuthor;
  if(countryDefault.isEmpty())countryDefault=BookMetadata.countryOf(authorDefault);
  ScrollView sc=new ScrollView(this);LinearLayout box=vertical();box.setPadding(dp(20),dp(4),dp(20),dp(9));sc.addView(box);
  EditText title=infoInput(box,"书名",b.title,200),author=infoInput(box,"作者",authorDefault,100),country=infoInput(box,"云端分类 · 国家",countryDefault,100);
  TextView preview=text("",13);preview.setPadding(0,dp(12),0,dp(8));box.addView(preview);
  CheckBox follow=new CheckBox(this);follow.setText("同步云端目录和文件名");follow.setChecked(true);if(cloud)box.addView(follow);
  TextView hint=text(cloud?"保存时会按修改后的信息整理这本云端书，保留阅读记录。云端原文件仅移动或改名，不覆盖已存在文件。离线时下次同步处理。":"只修改书架信息，不修改 EPUB/PDF 原文件。有需要上传时会使用下面的分类。",12);box.addView(hint);
  boolean[] manualCountry={false},changingCountry={false};Runnable update=()->preview.setText("云端目录： "+Dav.groupName(country.getText().toString(),"待分类")+" / "+Dav.groupName(BookMetadata.preferredAuthor(author.getText().toString().trim()),"未知作者"));
  country.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){if(!changingCountry[0])manualCountry[0]=true;update.run();}public void afterTextChanged(Editable e){}});
  author.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){if(!manualCountry[0]){changingCountry[0]=true;country.setText(BookMetadata.countryOf(s.toString().trim()));changingCountry[0]=false;}update.run();}public void afterTextChanged(Editable e){}});update.run();
  androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(this).setTitle("编辑书籍信息").setView(sc).setNegativeButton("取消",null).setPositiveButton("保存",null).create();dialog.show();dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
   String titleValue=title.getText().toString().trim(),authorValue=author.getText().toString().trim();if(titleValue.isEmpty()){title.setError("书名不能为空");return;}if(busy){message("书库正在同步，请稍后保存");return;}
   boolean renamed=!titleValue.equals(b.title),authorChanged=!authorValue.equals(b.author);
   if(renamed){b.title=titleValue;b.manualTitle=true;}if(authorChanged){b.author=authorValue;b.manualAuthor=true;}
   b.categoryAuthor=Dav.groupName(BookMetadata.preferredAuthor(authorValue),"未知作者");b.categoryCountry=Dav.groupName(BookMetadata.canonicalCountry(country.getText().toString().trim()),"待分类");
   if(cloud){if(follow.isChecked()){b.movePending=true;b.renamePending=b.renamePending||renamed;}else{b.movePending=false;b.renamePending=false;}}
   dialog.dismiss();job("保存书籍信息…",()->store.save(),()->{if(cloud&&b.movePending){needSync=true;if(dav!=null)sync(false);else message("已保存，连接云端后将重新分类。");}});
  });
 } void deleteOptions(Book b){if(!managementAllowed())return;
  if(busy)return;
  new MaterialAlertDialogBuilder(this).setTitle("删除《"+b.title+"》").setItems(new String[]{"从本地删除","从云端删除","云端和本地一起删除"},(dialog,which)->confirmDelete(b,which)).setNegativeButton("取消",null).show();
 }
 void confirmDelete(Book b,int which){
  boolean local=b.offline(),remote=!b.remote.isEmpty();
  if(which==0&&!local){message("这本书尚未缓存到本地，无需删除本地副本。");return;}
  if(which==1&&!remote){message("这本书还没有云端副本。");return;}
  if(!local&&!remote){message("没有可删除的书籍副本。");return;}
  final boolean eraseLocal=which==0||which==2,eraseCloud=(which==1||which==2)&&remote;
  final Dav connection=dav;
  if(eraseCloud&&(connection==null||!online())){message("请先连接 WebDAV 并确认网络可用；未删除任何副本。");return;}
  String explanation;
  if(which==0)explanation=remote?"删除手机中已下载的书籍与解包缓存，保留云端书籍、阅读进度及封面缩略图。之后仍可重新下载。":"这本书仅在本地，删除后将从页间书架移除，不影响导入时的原文件。";
  else if(which==1)explanation=local?"永久删除云端书籍，保留手机内的副本和阅读记录。不会自动重新上传。":"永久删除云端书籍；此书未下载到本地，删除后将从书架移除。";
  else explanation=remote?"永久删除云端书籍与手机缓存。如果云端删除失败，不会删除本地书籍。":"目前只有本地副本，将清除手机中的书籍缓存并从书架移除。";
  if(eraseCloud){okhttp3.HttpUrl target=okhttp3.HttpUrl.parse(b.remote);if(target==null||!connection.safe(target)){message("云端路径无效，未删除任何副本");return;}explanation+="\n\n云端路径：/"+String.join("/",Dav.parts(target));}
  new MaterialAlertDialogBuilder(this).setTitle(which==0?"确认本地删除":which==1?"确认云端删除":"确认删除全部副本").setMessage(explanation).setNegativeButton("取消",null).setPositiveButton("确认删除",(d,w)->job("正在删除书籍…",()->{
   synchronized(jackets.locks[b.id.hashCode()&3]){
    if(eraseCloud){connection.deleteBook(b);b.autoCache=false;b.remote="";b.pending=false;b.movePending=false;b.renamePending=false;store.save();}
    if(eraseLocal){BookFiles.remove(store.root,b.id,b.format,b.file,b.remote.isEmpty());b.file="";b.cover="";b.autoCache=false;b.pending=false;store.save();}
    if(!b.offline()&&b.remote.isEmpty()){BookFiles.thumbnail(store.root,b.id,b.format);store.books.remove(b);jackets.cache.remove(b.id);}
    else if(eraseLocal){jackets.cache.remove(b.id);}
    jackets.failed.remove(b.id+"L");jackets.failed.remove(b.id+"R");store.save();
   }
  },null)).show();
 } @Override public void onBackPressed(){if(tab==2&&stats.page!=0){stats.open(0);return;}if(tab==3){switchTab(0);return;}super.onBackPressed();}
 @Override protected void onDestroy(){if(connectivity!=null&&networkCallback!=null)try{connectivity.unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}if(syncWork!=null)syncWork.stop();if(bookWork!=null)bookWork.stop();super.onDestroy();jackets.pool.shutdownNow();executor.shutdownNow();syncExecutor.shutdown();downloadExecutor.shutdownNow();}
}
