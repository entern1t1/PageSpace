package com.xz1.reader;
import android.content.*;
import android.animation.ValueAnimator;
import java.util.concurrent.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
public class ReaderActivity extends AppCompatActivity {
 Store store;Book book;Epub epub;PagedWebView web;ImageView image;PdfRenderer pdf;ParcelFileDescriptor fd;
 FrameLayout root,pdfFrame;LinearLayout content,top,bottom;int stableStatusTop=-1;boolean readerBarsReady=false;ImageView pdfNeighbor;ExecutorService pdfWorker;volatile int pdfSerial;int pdfCount;boolean pdfRendering;int pdfShownPage=-1,pdfPreviewPage=-1;Bitmap pdfPreviewBitmap;final LinkedHashMap<String,Bitmap> pdfCache=new LinkedHashMap<>(4,.75f,true);long pdfCacheBytes;static final long PDF_CACHE_LIMIT=18L*1024*1024;boolean controls=false;TextView counter,counterTitle,chromeTitle,prev,next,percentButton; ProgressPill progressPill;
 androidx.appcompat.app.AlertDialog noteDialog;int noteRequestSerial=0;
 int page=0,restoreY=0,screen=0,screens=1,pendingScreen=0;volatile int loadSerial=0; float pendingFraction=-1;double pendingBookWithin=-1; boolean legacyRestore=false;boolean manual=false,ready=false,loading=false;int font=19,line=170,margin=18,family=0,align=0,paragraph=65,letter=0,tapWidth=18,tapLeft=0,tapCenter=1,tapRight=2;boolean bold=false,spread=false,pdfCrop=false,selectionActive=false;Bitmap shownBitmap;volatile boolean destroyed=false;final ArrayDeque<Integer> queuedTurns=new ArrayDeque<>();boolean turnGesture=false,foregroundReading=false;ValueAnimator settleAnimation;String requestedFragment="";int chapterSlide=0;
 EpubContents.Catalog tocCatalog;List<EpubContents.Entry> tocEntries;boolean tocLoading;final Map<Integer,Integer> tocScreens=new HashMap<>();int tocMeasureGeneration=0;DirectoryPanel directoryPanel;String requestedUrl="";volatile String currentStyle="";final ExecutorService htmlWorker=Executors.newSingleThreadExecutor();final LinkedHashMap<String,byte[]> warmHtml=new LinkedHashMap<>(4,.75f,true);long htmlBytes;static final int HTML_CACHE_LIMIT=4*1024*1024,HTML_ENTRY_LIMIT=2*1024*1024;
 final Runnable delayedSave=new Runnable(){public void run(){if(destroyed||!ready||!foregroundReading)return;if(turnGesture||settleAnimation!=null&&settleAnimation.isRunning()||loading){handler.postDelayed(this,260);return;}saveCatalog();}};
 final Runnable drainTurn=new Runnable(){public void run(){if(!destroyed&&foregroundReading&&ready&&!loading&&!turnGesture&&!queuedTurns.isEmpty()){int d=queuedTurns.poll();turn(d);if(!loading&&!queuedTurns.isEmpty())handler.postDelayed(this,85);}}};
 long active=0;final Handler handler=new Handler(Looper.getMainLooper());
 final Runnable tick=new Runnable(){public void run(){record();queueSave();handler.postDelayed(this,30000);}};
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 TextView text(String s,int n){TextView t=new TextView(this);t.setText(s);t.setTextSize(n);return t;}
 MaterialButton button(String s,Runnable r){MaterialButton b=new MaterialButton(this,null,com.google.android.material.R.attr.materialButtonOutlinedStyle);b.setText(s);b.setAllCaps(false);b.setCornerRadius(dp(20));b.setOnClickListener(v->r.run());return b;}
 @Override public void onCreate(Bundle b){super.onCreate(b);try{store=new Store(this);book=store.find(getIntent().getStringExtra("id"));if(book==null||!book.offline())throw new IOException("书籍尚未缓存");page=book.chapter;restoreY=book.scroll;pendingScreen=Math.max(0,book.readerPage);if(book.readerPage>=0&&book.readerPages>1)pendingFraction=(float)book.readerPage/(book.readerPages-1);legacyRestore=book.readerPage<0 && book.scroll>0;android.content.SharedPreferences p=getSharedPreferences("reading",0);manual=p.getBoolean("manual",false);font=p.getInt("font",19);line=p.getInt("line",170);margin=p.getInt("margin",18);family=p.getInt("family",0);align=p.getInt("align",0);paragraph=p.getInt("paragraph",65);letter=p.getInt("letter",0);bold=p.getBoolean("bold",false);spread=p.getBoolean("spread",false);pdfCrop=p.getBoolean("pdfCrop",false);tapWidth=p.getInt("tapWidth",18);tapLeft=p.getInt("tapLeft",0);tapCenter=p.getInt("tapCenter",1);tapRight=p.getInt("tapRight",2);readPageInfoSettings(p);String markId=getIntent().getStringExtra("mark");if(markId!=null)for(Mark m:Mark.all(book))if(m.id.equals(markId)){page=m.chapter;pendingScreen=m.screen;pendingFraction=m.fraction;legacyRestore=false;book.progressAt=System.currentTimeMillis();break;}
 paperColor=book.format.equals("epub")?Color.WHITE:0xfffaf9f5;root=new FrameLayout(this);root.setBackgroundColor(paperColor);
 content=new LinearLayout(this);content.setOrientation(1);root.addView(content,new FrameLayout.LayoutParams(-1,-1));
 // Fixed-height corner bands outside the readable body (never overlay book text).
 immersiveTop=infoBand(0);content.addView(immersiveTop,new LinearLayout.LayoutParams(-1,infoBandHeight()));
 top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(5),0,dp(5),0);top.setBackground(toolSurface());top.setElevation(dp(4));
 TextView back=chrome("‹",this::finish);back.setContentDescription("返回书架");top.addView(back,dp(46),dp(52));chromeTitle=text(book.title,15);chromeTitle.setTextColor(0xff1c2638);chromeTitle.setTypeface(Typeface.create("sans-serif-medium",0));chromeTitle.setMaxLines(1);chromeTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);chromeTitle.setGravity(Gravity.CENTER);top.addView(chromeTitle,new LinearLayout.LayoutParams(0,-2,1));top.addView(new Space(this),dp(46),dp(52));FrameLayout.LayoutParams topParams=new FrameLayout.LayoutParams(-1,dp(52),Gravity.TOP);topParams.setMargins(dp(12),dp(6),dp(12),0);root.addView(top,topParams);
 // Two compact rows: navigation/progress, then actual location and reading tools.
 bottom=new LinearLayout(this);bottom.setOrientation(1);bottom.setElevation(dp(4));
 progressPill=new ProgressPill();
 prev=chrome("‹",()->turn(-1));next=chrome("›",()->turn(1));fillArrow(prev,()->turn(-1),"上一页");fillArrow(next,()->turn(1),"下一页");
 TextView toc=chrome("☰  目录",this::chapterMenu);toc.setTextSize(14);toc.setTextColor(0xff1c2638);toc.setContentDescription("章节目录");
 percentButton=chrome("",this::jump);percentButton.setTextSize(15);percentButton.setTextColor(0xff1c2638);percentButton.setSingleLine(true);percentButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
 progressPill.addView(prev,new LinearLayout.LayoutParams(dp(44),dp(44)));progressPill.addView(toc,new LinearLayout.LayoutParams(dp(81),dp(46)));progressPill.addView(percentButton,new LinearLayout.LayoutParams(0,dp(46),1));progressPill.addView(next,new LinearLayout.LayoutParams(dp(44),dp(44)));bottom.addView(progressPill,new LinearLayout.LayoutParams(-1,dp(52)));
 LinearLayout statusRow=new LinearLayout(this);statusRow.setGravity(Gravity.CENTER_VERTICAL);statusRow.setPadding(dp(10),dp(3),dp(4),dp(3));statusRow.setBackground(toolSurface());
 LinearLayout status=new LinearLayout(this);status.setOrientation(1);status.setGravity(Gravity.CENTER_VERTICAL);status.setPadding(dp(4),0,dp(4),0);
 counterTitle=text("",14);counterTitle.setTextColor(0xff1c2638);counterTitle.setTypeface(Typeface.create("sans-serif-medium",0));counterTitle.setGravity(Gravity.START);counterTitle.setSingleLine(true);counterTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
 counter=text("",11);counter.setTextColor(0xff657185);counter.setGravity(Gravity.START);counter.setSingleLine(true);counter.setEllipsize(android.text.TextUtils.TruncateAt.END);
 status.addView(counterTitle,new LinearLayout.LayoutParams(-1,-2));status.addView(counter,new LinearLayout.LayoutParams(-1,-2));statusRow.addView(status,new LinearLayout.LayoutParams(0,-1,1));
 TextView excerpt=chrome("摘录",this::markMenu);excerpt.setTextSize(14);excerpt.setContentDescription("摘录与笔记");excerpt.setBackground(chromeRounded(0xffedf2fa,18));LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(dp(50),dp(44));ep.leftMargin=dp(4);statusRow.addView(excerpt,ep);
 TextView typography=chrome("Aa",this::layoutDialog);typography.setTextSize(17);typography.setContentDescription("阅读排版与字号");typography.setBackground(chromeRounded(0xffedf2fa,18));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(44),dp(44));ap.leftMargin=dp(4);statusRow.addView(typography,ap);
 LinearLayout.LayoutParams statusParams=new LinearLayout.LayoutParams(-1,dp(54));statusParams.topMargin=dp(6);bottom.addView(statusRow,statusParams);
 FrameLayout.LayoutParams bottomParams=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);bottomParams.setMargins(dp(12),0,dp(12),dp(6));root.addView(bottom,bottomParams);setContentView(root);showControls(false);
 configureReaderBars(); if(book.format.equals("epub")){epub=new Epub(store,book);initWeb();}else{fd=ParcelFileDescriptor.open(new File(book.file),ParcelFileDescriptor.MODE_READ_ONLY);pdf=new PdfRenderer(fd);pdfCount=pdf.getPageCount();pdfWorker=Executors.newSingleThreadExecutor();pdfFrame=new FrameLayout(this);image=new ImageView(this);image.setAdjustViewBounds(true);image.setScaleType(ImageView.ScaleType.FIT_CENTER);pdfNeighbor=new ImageView(this);pdfNeighbor.setAdjustViewBounds(true);pdfNeighbor.setScaleType(ImageView.ScaleType.FIT_CENTER);pdfNeighbor.setVisibility(View.INVISIBLE);pdfFrame.addView(pdfNeighbor,new FrameLayout.LayoutParams(-1,-1));pdfFrame.addView(image,new FrameLayout.LayoutParams(-1,-1));pdfFrame.setOnTouchListener(new View.OnTouchListener(){float x,y;long at;boolean drag,vertical;public boolean onTouch(View v,MotionEvent e){int action=e.getActionMasked();int slop=ViewConfiguration.get(ReaderActivity.this).getScaledTouchSlop();if(action==MotionEvent.ACTION_DOWN){if(!loading)resetPdfDrag();x=e.getX();y=e.getY();at=e.getEventTime();drag=vertical=false;turnGesture=true;return true;}if(action==MotionEvent.ACTION_POINTER_DOWN){vertical=true;drag=false;if(!loading)resetPdfDrag();return true;}if(action==MotionEvent.ACTION_MOVE){float dx=e.getX()-x,dy=e.getY()-y;if(!drag&&!vertical){drag=TurnMotion.horizontal(dx,dy,slop);vertical=!drag&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx);}if(drag&&!loading)dragPdf(dx);return true;}if(action==MotionEvent.ACTION_UP){turnGesture=false;float dx=e.getX()-x,dy=e.getY()-y;int direction=vertical?0:TurnMotion.direction(dx,dy,e.getEventTime()-at,pdfFrame.getWidth(),getResources().getDisplayMetrics().density);if(direction!=0){turn(direction);}else{if(!loading)resetPdfDrag();if(!drag&&!vertical&&Math.abs(dx)<slop&&Math.abs(dy)<slop)tap(e.getX()/Math.max(1,v.getWidth()));}scheduleDrain();return true;}if(action==MotionEvent.ACTION_CANCEL){turnGesture=false;if(!loading)resetPdfDrag();scheduleDrain();return true;}return true;}});content.addView(pdfFrame,new LinearLayout.LayoutParams(-1,0,1));}

 immersiveBottom=infoBand(2);content.addView(immersiveBottom,new LinearLayout.LayoutParams(-1,infoBandHeight()));updateInfoVisibility();page=Math.max(0,Math.min(page,count()-1));book.locations=count();book.progressSpan=epub==null&&spread?2:1;if(book.progressAt==0)book.progressAt=book.last>0?book.last:System.currentTimeMillis();ready=true;book.last=System.currentTimeMillis();show(restoreY);if(epub!=null)loadToc();
 }catch(Exception e){new MaterialAlertDialogBuilder(this).setTitle("无法打开").setMessage(e.getMessage()).setPositiveButton("返回",(x,w)->finish()).show();}}
 // Layout under the status bar but reserve its stable safe inset in both states:
 // the reader viewport and page count do not jump when controls reveal system time/battery.
 int infoBandHeight(){return Math.max(dp(20),Math.round(11f*getResources().getDisplayMetrics().scaledDensity*1.25f)+dp(2));}
 // Four independent page-corner labels. Always reserve identical bands, including when a label is hidden.
 static final int INFO_CHAPTER=0,INFO_BOOK=1,INFO_BATTERY=2,INFO_TIME=3,INFO_PROGRESS=4,INFO_PAGES=5,INFO_HIDDEN=6;
 static final String[] INFO_CHOICES={"当前章节","书名","电量","时间","整书进度","当前页码（EPUB 本章）","隐藏"};
 static final String[] INFO_KEYS={"infoTopLeft","infoTopRight","infoBottomLeft","infoBottomRight"};
 static final int[] INFO_DEFAULT={INFO_CHAPTER,INFO_BATTERY,INFO_PROGRESS,INFO_PAGES};
 final int[] pageInfo=INFO_DEFAULT.clone();final TextView[] cornerViews=new TextView[4];
 int paperColor=0xfffaf9f5;LinearLayout immersiveTop,immersiveBottom;String committedInfoTitle="",committedInfoProgress="",committedInfoPages="";int batteryPercent=-1;boolean batteryRegistered=false;
 final BroadcastReceiver pageBattery=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){readPageBattery(i);}};
 final Runnable pageClock=new Runnable(){public void run(){if(!infoIsVisible()||!infoUses(INFO_TIME))return;updatePageInfo();schedulePageClock();}};
 void readPageBattery(Intent i){if(i==null)return;int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,0);batteryPercent=level<0||scale<=0?-1:ReaderMath.clamp(Math.round(100f*level/scale),0,100);updatePageInfo();}
 void readPageInfoSettings(android.content.SharedPreferences prefs){for(int i=0;i<4;i++)pageInfo[i]=ReaderMath.clamp(prefs.getInt(INFO_KEYS[i],INFO_DEFAULT[i]),INFO_CHAPTER,INFO_HIDDEN);}
 LinearLayout infoBand(int start){
  LinearLayout band=new LinearLayout(this);band.setGravity(Gravity.CENTER_VERTICAL);band.setBackgroundColor(paperColor);band.setPadding(dp(18),0,dp(18),0);
  for(int j=0;j<2;j++){int i=start+j;TextView v=text("",11);v.setTextColor(0xff657185);v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setGravity(Gravity.CENTER_VERTICAL|(j==0?Gravity.START:Gravity.END));if(j==0)v.setPadding(0,0,dp(5),0);else v.setPadding(dp(5),0,0,0);cornerViews[i]=v;band.addView(v,new LinearLayout.LayoutParams(0,-1,1));}
  return band;
 }
 boolean infoUses(int kind){for(int value:pageInfo)if(value==kind)return true;return false;}
 boolean infoIsVisible(){return foregroundReading&&ready&&!destroyed&&!controls;}
 String pageInfoText(int kind){switch(kind){case INFO_CHAPTER:return committedInfoTitle;case INFO_BOOK:return book==null?"":book.title;case INFO_BATTERY:return batteryPercent<0?"电量 —":"电量 "+batteryPercent+"%";case INFO_TIME:return android.text.format.DateFormat.getTimeFormat(this).format(new Date());case INFO_PROGRESS:return committedInfoProgress;case INFO_PAGES:return committedInfoPages;default:return "";}}
 void updatePageInfo(){for(int i=0;i<4;i++){TextView v=cornerViews[i];if(v==null)continue;String value=pageInfoText(pageInfo[i]);if(!value.contentEquals(v.getText()))v.setText(value);v.setContentDescription(value.isEmpty()?null:INFO_CHOICES[pageInfo[i]]+"："+value);v.setImportantForAccessibility(value.isEmpty()?View.IMPORTANT_FOR_ACCESSIBILITY_NO:View.IMPORTANT_FOR_ACCESSIBILITY_YES);}}
 void updateInfoVisibility(){if(immersiveTop!=null)immersiveTop.setVisibility(controls?View.INVISIBLE:View.VISIBLE);if(immersiveBottom!=null)immersiveBottom.setVisibility(controls?View.INVISIBLE:View.VISIBLE);}
 void schedulePageClock(){handler.removeCallbacks(pageClock);if(infoIsVisible()&&infoUses(INFO_TIME)){long delay=60000-System.currentTimeMillis()%60000;handler.postDelayed(pageClock,Math.max(250,delay));}}
 void stopPageInfoObservers(){handler.removeCallbacks(pageClock);if(batteryRegistered){try{unregisterReceiver(pageBattery);}catch(Exception ignored){}batteryRegistered=false;}}
 void refreshPageInfoObservers(){stopPageInfoObservers();if(infoIsVisible()){if(infoUses(INFO_BATTERY))try{IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);Intent i=Build.VERSION.SDK_INT>=33?registerReceiver(pageBattery,filter,Context.RECEIVER_NOT_EXPORTED):registerReceiver(pageBattery,filter);batteryRegistered=true;readPageBattery(i);}catch(Exception ignored){batteryRegistered=false;}schedulePageClock();}updatePageInfo();}
 void pageInfoDialog(){
  ScrollView sc=new ScrollView(this);LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(20),dp(6),dp(20),dp(8));sc.addView(form);
  TextView tip=text("沉浸阅读时显示所选信息，隐藏的角不占额外空间，也不会改变正文分页。EPUB 进度按章节及当前章节分页估算。",13);tip.setTextColor(0xff657185);form.addView(tip);
  String[] names={"左上角","右上角","左下角","右下角"};Spinner[] choices=new Spinner[4];for(int i=0;i<4;i++)choices[i]=choice(form,names[i],INFO_CHOICES,pageInfo[i]);
  new MaterialAlertDialogBuilder(this).setTitle("阅读页信息").setView(sc).setNegativeButton("取消",null).setPositiveButton("应用",(d,w)->{
   android.content.SharedPreferences.Editor ed=getSharedPreferences("reading",0).edit();for(int i=0;i<4;i++){pageInfo[i]=ReaderMath.clamp(choices[i].getSelectedItemPosition(),INFO_CHAPTER,INFO_HIDDEN);ed.putInt(INFO_KEYS[i],pageInfo[i]);}ed.apply();refreshPageInfoObservers();
  }).show();
 }
 /** Match reader chrome to the book's actual solid CSS paper, without modifying its CSS or text. */
 void matchEpubPaper(int token){
  if(web==null||destroyed||token!=loadSerial)return;
  String js="(function(){try{var c=document.createElement('canvas');c.width=c.height=1;var x=c.getContext('2d');x.fillStyle='#ffffff';x.fillRect(0,0,1,1);[document.documentElement,document.body].forEach(function(n){if(n){x.fillStyle=getComputedStyle(n).backgroundColor;x.fillRect(0,0,1,1);}});var p=x.getImageData(0,0,1,1).data;return (p[0]<<16)|(p[1]<<8)|p[2];}catch(e){return 16777215;}})()";
  web.evaluateJavascript(js,v->{if(destroyed||token!=loadSerial||loading)return;try{int rgb=Integer.parseInt(v);if(rgb>=0&&rgb<=0xffffff)applyPaperColor(0xff000000|rgb);}catch(Exception ignored){}});
 }
 void applyPaperColor(int color){
  if(paperColor==color)return;paperColor=color;root.setBackgroundColor(color);immersiveTop.setBackgroundColor(color);immersiveBottom.setBackgroundColor(color);
  int ink=Color.luminance(color)>.35f?0xff657185:0xffd4d9e3;for(TextView v:cornerViews)if(v!=null)v.setTextColor(ink);
  getWindow().setNavigationBarColor(color);if(readerBarsReady)applyReaderBars(controls);
 }
 void configureReaderBars(){
  Window w=getWindow();w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(paperColor);
  if(Build.VERSION.SDK_INT>=29)w.setStatusBarContrastEnforced(false);
  root.setOnApplyWindowInsetsListener((v,insets)->{
   int safe;
   if(Build.VERSION.SDK_INT>=30){safe=insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout()).top;}
   else{safe=insets.getStableInsetTop();if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null)safe=Math.max(safe,insets.getDisplayCutout().getSafeInsetTop());}
   if(safe!=stableStatusTop){stableStatusTop=safe;content.setPadding(0,safe,0,0);FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)top.getLayoutParams();lp.topMargin=safe+dp(6);top.setLayoutParams(lp);}
   return insets;
  });
  readerBarsReady=true;applyReaderBars(controls);root.requestApplyInsets();
 }
 void applyReaderBars(boolean visible){
  if(!readerBarsReady)return;Window w=getWindow();View decor=w.getDecorView();
  boolean light=Color.luminance(paperColor)>.35f;int base=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
  if(Build.VERSION.SDK_INT>=30){
   WindowInsetsController controller=w.getInsetsController();if(controller!=null){
    decor.setSystemUiVisibility(base);
    int appearance=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
    controller.setSystemBarsAppearance(light?appearance:0,appearance);controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    if(visible)controller.show(WindowInsets.Type.statusBars());else controller.hide(WindowInsets.Type.statusBars());
   }else decor.setSystemUiVisibility(base|(visible?0:View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY));
  }else decor.setSystemUiVisibility(base|(visible?0:View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY));
  root.requestApplyInsets();
 }
 void restoreReaderBars(){if(!readerBarsReady)return;Window w=getWindow();w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);if(Build.VERSION.SDK_INT>=30&&w.getInsetsController()!=null)w.getInsetsController().show(WindowInsets.Type.statusBars());}
 @Override public void finish(){restoreReaderBars();super.finish();}
 void showControls(boolean visible){if(!visible&&progressPill!=null)progressPill.cancelScrub();controls=visible;top.setVisibility(visible?View.VISIBLE:View.GONE);bottom.setVisibility(visible?View.VISIBLE:View.GONE);updateInfoVisibility();if(readerBarsReady)applyReaderBars(visible);refreshPageInfoObservers();} void toggleControls(){showControls(!controls);} @Override public void onBackPressed(){if(controls){showControls(false);}else super.onBackPressed();} void initWeb(){web=new PagedWebView();web.setHorizontalScrollBarEnabled(false);web.setVerticalScrollBarEnabled(false);web.setOverScrollMode(View.OVER_SCROLL_NEVER);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true); /* Native selection/annotation only: all EPUB scripts prohibited by CSP; no JS bridge. */s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setDomStorageEnabled(false);s.setSupportZoom(false);s.setBuiltInZoomControls(false);s.setDisplayZoomControls(false);s.setDefaultTextEncodingName("UTF-8");s.setUseWideViewPort(true);s.setLoadWithOverviewMode(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setCacheMode(WebSettings.LOAD_NO_CACHE);
 web.setWebViewClient(new WebViewClient(){
  @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){return local(request.getUrl());}
  @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest r){Uri u=r.getUrl();if(!r.isForMainFrame()||!localReaderUri(u))return true;if("/.ps-reader-footnote".equals(u.getPath()))routeFootnote(u);else openReaderLink(u,false,"");return true;}
  @Override public void onReceivedError(WebView view,WebResourceRequest r,WebResourceError error){if(r.isForMainFrame()&&loading&&sameChapterUrl(r.getUrl().toString(),requestedUrl)){queuedTurns.clear();loading=false;new MaterialAlertDialogBuilder(ReaderActivity.this).setTitle("章节暂时无法显示").setMessage("可重试本章，或返回书架；已保存的阅读位置不受影响。").setPositiveButton("重试",(d,w)->show(0)).setNegativeButton("返回",(d,w)->finish()).show();}}
  @Override public void onPageFinished(WebView v,String loaded){if(web!=null&&loading&&sameChapterUrl(loaded,requestedUrl)){final int token=loadSerial;try{web.postVisualStateCallback(token,new WebView.VisualStateCallback(){@Override public void onComplete(long ignored){probeLayout(token,-1,0);}});}catch(RuntimeException ignored){}web.postDelayed(()->probeLayout(token,-1,0),100);}}
 });content.addView(web,new LinearLayout.LayoutParams(-1,0,1));}
 android.graphics.drawable.GradientDrawable toolSurface(){android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setColor(0xfffafbfe);g.setCornerRadius(dp(24));g.setStroke(dp(1),0xffe1e6ef);return g;}
 GradientDrawable chromeRounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView chrome(String s,Runnable r){TextView t=text(s,21);t.setGravity(Gravity.CENTER);t.setTextColor(0xff365cad);t.setTypeface(Typeface.create("sans-serif-medium",0));t.setOnClickListener(v->r.run());return t;}
 boolean sameChapterUrl(String a,String b){if(a==null||b==null)return false;int x=a.indexOf('#'),y=b.indexOf('#');return (x<0?a:a.substring(0,x)).equals(y<0?b:b.substring(0,y));}
 void probeLayout(int token,int prior,int frames){if(destroyed||web==null||!loading||token!=loadSerial)return;if(web.getWidth()<=0&&frames<8){web.postOnAnimation(()->probeLayout(token,prior,frames+1));return;}int total=web.pageTotal();if(total!=prior&&frames<5){web.postOnAnimation(()->probeLayout(token,total,frames+1));return;}screens=total;int target=pendingScreen==Integer.MAX_VALUE?total-1:pendingScreen;if(pendingFraction>=0)target=Math.round(pendingFraction*Math.max(0,total-1));if(pendingBookWithin>=0)target=BookProgress.screenAt(pendingBookWithin,total);pendingBookWithin=-1;if(legacyRestore)target=Math.max(0,restoreY/Math.max(1,web.getHeight()));legacyRestore=false;pendingFraction=-1;loading=false;setScreen(target);int slide=chapterSlide;chapterSlide=0;if(slide!=0&&!turnGesture&&queuedTurns.isEmpty())slideChapterIn(slide);if(hasChapterMarks())refreshMarks();String fragment=requestedFragment;requestedFragment="";if(!fragment.isEmpty())jumpFragment(fragment,token);measureTocAnchors();installNoteLinks(token);matchEpubPaper(token);queueSave();warmNeighbors(token);scheduleDrain();}
 final class PagedWebView extends WebView {
  float downX,downY;int anchor;boolean dragging,verticalDrag;long downAt;
  PagedWebView(){super(ReaderActivity.this);}
  int maxScroll(){return Math.max(0,computeHorizontalScrollRange()-getWidth());}
  int pageTotal(){return TurnMotion.pageCount(computeHorizontalScrollRange(),getWidth());}
  int pageX(int target){return TurnMotion.targetX(target,getWidth(),maxScroll());}
  void snap(int target){setTranslationX(0);scrollTo(pageX(target),0);}
  @Override public boolean onTouchEvent(MotionEvent e){
   if(selectionActive)return super.onTouchEvent(e);int action=e.getActionMasked();float density=getResources().getDisplayMetrics().density;int slop=ViewConfiguration.get(ReaderActivity.this).getScaledTouchSlop();
   if(action==MotionEvent.ACTION_DOWN){cancelSettle();setTranslationX(0);anchor=getScrollX();downX=e.getX();downY=e.getY();downAt=e.getEventTime();dragging=false;verticalDrag=false;turnGesture=true;return super.onTouchEvent(e);}
   if(action==MotionEvent.ACTION_POINTER_DOWN){turnGesture=false;dragging=false;verticalDrag=true;snap(screen);return super.onTouchEvent(e);}
   if(action==MotionEvent.ACTION_MOVE){float dx=e.getX()-downX,dy=e.getY()-downY;if(!dragging&&!verticalDrag&&(TurnMotion.horizontal(dx,dy,slop)||Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx))){dragging=TurnMotion.horizontal(dx,dy,slop);verticalDrag=!dragging;MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.onTouchEvent(cancel);cancel.recycle();}
    if(dragging){if(!loading){int dest=TurnMotion.dragX(anchor,dx,getWidth(),maxScroll());scrollTo(dest,0);float excess=(anchor-dx)-dest;setTranslationX(TurnMotion.edgeResistance(-excess,getWidth()));}return true;}if(verticalDrag)return true;}
   if(action==MotionEvent.ACTION_UP){turnGesture=false;float dx=e.getX()-downX,dy=e.getY()-downY;if(dragging||verticalDrag||Math.abs(dx)>slop){int direction=verticalDrag?0:TurnMotion.direction(dx,dy,e.getEventTime()-downAt,getWidth(),density);setTranslationX(0);if(direction!=0)turn(direction);else if(!loading)animateWebTo(screen);scheduleDrain();return true;}if(Math.abs(dx)<slop&&Math.abs(dy)<slop&&e.getEventTime()-downAt<400){MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.onTouchEvent(cancel);cancel.recycle();tapReaderWeb(e.getX(),e.getY());return true;}}
   if(action==MotionEvent.ACTION_CANCEL){turnGesture=false;dragging=false;verticalDrag=false;if(!loading)snap(screen);scheduleDrain();}
   return super.onTouchEvent(e);
  }
  @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);if(ready&&!loading&&oldw>0&&oldh>0&&(w!=oldw||h!=oldh)){float f=(float)screen/Math.max(1,screens-1);int token=loadSerial;postOnAnimation(()->{if(!loading&&web==this&&token==loadSerial){screens=pageTotal();setScreen(Math.round(f*Math.max(0,screens-1)));measureTocAnchors();queueSave();}});}}
 }
 void cancelSettle(){if(settleAnimation!=null){settleAnimation.cancel();settleAnimation=null;}}
 void animateWebTo(int target){if(web==null)return;cancelSettle();int from=web.getScrollX(),to=web.pageX(target);web.setTranslationX(0);long time=TurnMotion.settleMs(to-from,web.getWidth());if(time==0||!web.isShown()){web.scrollTo(to,0);return;}ValueAnimator a=ValueAnimator.ofInt(from,to);settleAnimation=a;a.setDuration(time);a.setInterpolator(new android.view.animation.DecelerateInterpolator(1.3f));a.addUpdateListener(v->{if(web!=null)web.scrollTo((Integer)v.getAnimatedValue(),0);});a.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator ignored){if(settleAnimation==a)settleAnimation=null;}});a.start();}
 void commitScreen(int target){screen=Math.max(0,Math.min(target,screens-1));if(book.chapter!=page||book.readerPage!=screen)book.progressAt=System.currentTimeMillis();book.readerPage=screen;book.readerPages=screens;book.chapter=page;book.scroll=0;updateCounter();}
 void slideChapterIn(int direction){if(web==null||!web.isShown())return;cancelSettle();float from=direction*web.getWidth()*.14f;web.setTranslationX(from);ValueAnimator a=ValueAnimator.ofFloat(from,0f);settleAnimation=a;a.setDuration(105);a.setInterpolator(new android.view.animation.DecelerateInterpolator(1.3f));a.addUpdateListener(v->{if(web!=null)web.setTranslationX((Float)v.getAnimatedValue());});a.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator ignored){if(settleAnimation==a){settleAnimation=null;if(web!=null)web.setTranslationX(0);}}});a.start();}
 void setScreen(int target){if(web==null)return;cancelSettle();screens=web.pageTotal();commitScreen(target);web.snap(screen);}
 void scheduleDrain(){handler.removeCallbacks(drainTurn);if(foregroundReading&&!loading&&!queuedTurns.isEmpty())handler.postDelayed(drainTurn,65);}
 void enqueueTurn(int delta){if(queuedTurns.size()<TurnMotion.QUEUE_LIMIT)queuedTurns.add(delta);}
 void turn(int delta){if(!ready||destroyed)return;if(loading){enqueueTurn(delta);return;}if(controls)showControls(false);if(epub==null){int target=TurnMotion.pdfTarget(page,count(),delta,spread);if(target>=0&&target!=page)move(target-page);else resetPdfDrag();return;}screens=web.pageTotal();int target=screen+delta;if(target>=0&&target<screens){record();book.progressAt=System.currentTimeMillis();commitScreen(target);animateWebTo(target);queueSave();return;}int chapter=page+delta;if(chapter<0||chapter>=count()){animateWebTo(screen);return;}record();cancelSettle();requestedFragment="";chapterSlide=delta;page=chapter;pendingScreen=delta<0?Integer.MAX_VALUE:0;pendingFraction=-1;pendingBookWithin=-1;legacyRestore=false;show(0);}
 String style(){int m=manual?margin:18;String[] families={"serif","sans-serif","monospace","system-ui"};String cssFamily=families[ReaderMath.clamp(family,0,3)];String cssAlign=align==1?"text-align:left!important;":align==2?"text-align:justify!important;":"";String size=manual?"html,body{font-size:"+font+"px!important;line-height:"+(line/100.0)+"!important;}body,p,div,span,li,blockquote{font-family:"+cssFamily+"!important;letter-spacing:"+(letter/100.0)+"em!important;"+(bold?"font-weight:600!important;":"")+cssAlign+"}p,div,span,li,blockquote{font-size:inherit!important;line-height:inherit!important;}p{margin-block:"+(paragraph/100.0)+"em!important;}":"";
 String width=spread?"calc((100vw - "+(4*m)+"px) / 2)":"calc(100vw - "+(2*m)+"px)";
 return "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,minimum-scale=1,maximum-scale=1,user-scalable=no\"><style>"+size+"html{height:100%!important;width:100%!important;overflow-y:hidden!important;overflow-x:auto!important;margin:0!important;padding:0!important;}body{box-sizing:border-box!important;width:100vw!important;height:100vh!important;max-height:100vh!important;margin:0!important;padding:"+m+"px!important;column-width:"+width+"!important;column-gap:"+(2*m)+"px!important;column-fill:auto!important;overflow:visible!important;overflow-wrap:break-word!important;}img,svg,video{max-width:100%!important;max-height:calc(100vh - "+(2*m)+"px)!important;object-fit:contain;height:auto!important;}table,pre{max-width:100%!important;white-space:pre-wrap!important;}h1,h2,h3{break-after:avoid-column;}p{orphans:2;widows:2;}html::-webkit-scrollbar{display:none;}span[data-ps-reader-highlight]{background:#f1d77b!important;border-radius:2px;box-decoration-break:clone;-webkit-box-decoration-break:clone;color:inherit!important;}</style>";}
 static String mime(String name){String n=name.toLowerCase(Locale.ROOT);if(n.endsWith(".xhtml")||n.endsWith(".html")||n.endsWith(".htm"))return "text/html";if(n.endsWith(".css"))return "text/css";if(n.endsWith(".jpg")||n.endsWith(".jpeg"))return "image/jpeg";if(n.endsWith(".png"))return "image/png";if(n.endsWith(".gif"))return "image/gif";if(n.endsWith(".svg"))return "image/svg+xml";if(n.endsWith(".webp"))return "image/webp";if(n.endsWith(".woff"))return "font/woff";if(n.endsWith(".woff2"))return "font/woff2";if(n.endsWith(".ttf"))return "font/ttf";if(n.endsWith(".otf"))return "font/otf";return "application/octet-stream";}
 WebResourceResponse denied(){return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
 WebResourceResponse local(Uri u){try{if(!"https".equals(u.getScheme())||!"reader.local".equals(u.getHost())||u.getPort()!=-1||u.getPath()==null||!u.getPath().startsWith("/"))return denied();File f=Epub.safe(epub.root,u.getPath().substring(1));if(!f.isFile())return denied();String m=epub.chapters.contains(f)?"text/html":mime(f.getName());InputStream in=m.equals("text/html")?new ByteArrayInputStream(chapterBytes(f,currentStyle)):new FileInputStream(f);

 Map<String,String> h=new HashMap<>();h.put("Content-Security-Policy","default-src 'none'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; font-src 'self' data:; media-src 'self'; frame-src 'none'; script-src 'none'; connect-src 'none'; form-action 'none'; base-uri 'none'");h.put("X-Content-Type-Options","nosniff");return new WebResourceResponse(m,m.startsWith("text/")?"UTF-8":null,200,"OK",h,in);
 }catch(Exception e){return denied();}}
 byte[] chapterBytes(File f,String css)throws IOException{String key=f.getAbsolutePath()+"\n"+css;synchronized(warmHtml){byte[] old=warmHtml.get(key);if(old!=null)return old;}String html;try(InputStream in=new FileInputStream(f)){html=new String(Store.read(in,16*1024*1024),StandardCharsets.UTF_8);}html=html.replaceAll("(?is)<meta\\s+[^>]*name\\s*=\\s*[\\x22\\x27]?viewport[\\x22\\x27]?[^>]*>","");String low=html.toLowerCase(Locale.ROOT);int at=low.indexOf("</head>");html=at>=0?html.substring(0,at)+css+html.substring(at):css+html;byte[] bytes=html.getBytes(StandardCharsets.UTF_8);if(bytes.length<=HTML_ENTRY_LIMIT&&!destroyed&&css.equals(currentStyle))synchronized(warmHtml){byte[] prior=warmHtml.put(key,bytes);if(prior!=null)htmlBytes-=prior.length;htmlBytes+=bytes.length;Iterator<byte[]> it=warmHtml.values().iterator();while((htmlBytes>HTML_CACHE_LIMIT||warmHtml.size()>3)&&it.hasNext()){htmlBytes-=it.next().length;it.remove();}}return bytes;}
 void warmNeighbors(int token){if(epub==null)return;int chapter=page;String css=currentStyle;handler.postDelayed(()->{if(destroyed||loading||token!=loadSerial||turnGesture)return;try{htmlWorker.execute(()->{for(int i:new int[]{chapter+1,chapter-1}){if(destroyed||token!=loadSerial||i<0||i>=epub.chapters.size())continue;File f=epub.chapters.get(i);if(f.length()>HTML_ENTRY_LIMIT)continue;try{chapterBytes(f,css);}catch(IOException ignored){}}});}catch(RejectedExecutionException ignored){}},120);}
 String url(File f){String relative=epub.root.toPath().relativize(f.toPath()).toString().replace(File.separatorChar,'/');return new Uri.Builder().scheme("https").authority("reader.local").path("/"+relative).build().toString();}
 int count(){return epub!=null?epub.chapters.size():pdfCount;}
 String currentTitle(){if(epub==null){int finish=Math.min(count(),page+(spread?2:1));return "第 "+(page+1)+(finish>page+1?"–"+finish:"")+" 页";}return ChapterLabels.title(tocCatalog,page,screen,tocScreens);}
 void updateCounter(){
  String title=currentTitle();chromeTitle.setText(book.title);counterTitle.setText(title);counterTitle.setContentDescription("当前章节："+title);committedInfoTitle=title;
  double ratio=BookProgress.fraction(page,count(),screen,screens,epub==null,spread?2:1);String percent=BookProgress.percent(ratio,epub==null);committedInfoProgress=percent;
  if(epub!=null){committedInfoPages="本章 "+(screen+1)+"/"+screens+(spread?" 跨页":" 页");counter.setText(percent+" · "+committedInfoPages);counter.setContentDescription("整书约略进度 "+percent+"，本章 "+(screen+1)+"/"+screens+(spread?" 跨页":" 页")+"；按章节和本章分页估算");prev.setEnabled(page>0||screen>0);next.setEnabled(page<count()-1||screen<screens-1);}
  else{int finish=Math.min(count(),page+(spread?2:1));String pos=(page+1)+(finish>page+1?"–"+finish:"")+"/"+count()+" 页";committedInfoPages=pos;counter.setText(percent+" · "+pos);counter.setContentDescription("整书 "+percent+"，第 "+pos);prev.setEnabled(page>0);next.setEnabled(page+(spread?2:1)<count());}
  progressPill.setCommitted(ratio,controls);updatePageInfo();
 }
 Bitmap renderPdf(int index,int width,boolean cropEnabled)throws Exception{try(PdfRenderer.Page p=pdf.openPage(index)){int height=Math.max(1,Math.round(width*(float)p.getHeight()/p.getWidth()));if(height>2048){width=Math.max(1,Math.round(width*2048f/height));height=2048;}Bitmap bitmap=Bitmap.createBitmap(Math.max(1,width),height,Bitmap.Config.ARGB_8888);bitmap.eraseColor(Color.WHITE);p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);if(!cropEnabled)return bitmap;Bitmap sample=Bitmap.createScaledBitmap(bitmap,Math.max(4,Math.min(180,bitmap.getWidth())),Math.max(4,Math.min(260,bitmap.getHeight())),true);int w=sample.getWidth(),h=sample.getHeight();int[] pix=new int[w*h];sample.getPixels(pix,0,w,0,0,w,h);if(sample!=bitmap)sample.recycle();int[] c=ReaderMath.crop(pix,w,h);int l=(int)(c[0]*(float)bitmap.getWidth()/w),t=(int)(c[1]*(float)bitmap.getHeight()/h),r=(int)Math.ceil(c[2]*(float)bitmap.getWidth()/w),b=(int)Math.ceil(c[3]*(float)bitmap.getHeight()/h);r=Math.min(bitmap.getWidth(),r);b=Math.min(bitmap.getHeight(),b);if(l==0&&t==0&&r==bitmap.getWidth()&&b==bitmap.getHeight())return bitmap;Bitmap crop=Bitmap.createBitmap(bitmap,l,t,Math.max(1,r-l),Math.max(1,b-t));if(crop!=bitmap)bitmap.recycle();return crop;}}
 void show(int y){restoreY=y;if(epub!=null){loading=true;loadSerial++;tocScreens.clear();tocMeasureGeneration++;String css=style();if(!css.equals(currentStyle)){currentStyle=css;synchronized(warmHtml){warmHtml.clear();htmlBytes=0;}}requestedUrl=Uri.parse(url(epub.chapters.get(page))).buildUpon().appendQueryParameter("psload",String.valueOf(loadSerial)).build().toString();web.loadUrl(requestedUrl);}else requestPdf(page);}
 int pdfWidth(){int width=pdfFrame==null?0:pdfFrame.getWidth();if(width<=0)width=getResources().getDisplayMetrics().widthPixels;return Math.max(480,Math.min(1440,width));}
 String pdfKey(int index,int width,boolean pair,boolean crop){return index+":"+width+":"+pair+":"+crop;}
 String pdfKey(int index){return pdfKey(index,pdfWidth(),spread,pdfCrop);}
 void resetPdfDrag(){cancelSettle();if(image!=null)image.setTranslationX(0);if(pdfNeighbor!=null){pdfNeighbor.setTranslationX(0);pdfNeighbor.setVisibility(View.INVISIBLE);pdfNeighbor.setImageDrawable(null);}pdfPreviewBitmap=null;pdfPreviewPage=-1;}
 void dragPdf(float dx){if(image==null||pdfFrame==null||loading||shownBitmap==null)return;int direction=dx<0?1:-1,target=TurnMotion.pdfTarget(pdfShownPage,count(),direction,spread);int w=Math.max(1,pdfFrame.getWidth());Bitmap b=target<0?null:pdfCache.get(pdfKey(target));if(b==null){pdfNeighbor.setVisibility(View.INVISIBLE);image.setTranslationX(TurnMotion.edgeResistance(dx,w));pdfPreviewBitmap=null;pdfPreviewPage=-1;return;}if(pdfPreviewBitmap!=b){pdfPreviewBitmap=b;pdfPreviewPage=target;pdfNeighbor.setImageBitmap(b);}float x=Math.max(-w,Math.min(w,dx));pdfNeighbor.setTranslationX(x+direction*w);pdfNeighbor.setVisibility(View.VISIBLE);image.setTranslationX(x);}
 Bitmap makePdf(int index,int width,boolean doublePage,boolean crop)throws Exception{boolean pair=doublePage&&index+1<pdfCount;Bitmap first=null,second=null;try{first=renderPdf(index,pair?width/2:width,crop);if(!pair){Bitmap result=first;first=null;return result;}second=renderPdf(index+1,width/2,crop);int gap=dp(6),h=Math.max(first.getHeight(),second.getHeight());Bitmap output=Bitmap.createBitmap(first.getWidth()+second.getWidth()+gap,h,Bitmap.Config.ARGB_8888);output.eraseColor(Color.WHITE);Canvas canvas=new Canvas(output);canvas.drawBitmap(first,0,(h-first.getHeight())/2f,null);canvas.drawBitmap(second,first.getWidth()+gap,(h-second.getHeight())/2f,null);return output;}finally{if(first!=null)first.recycle();if(second!=null)second.recycle();}}
 void trimPdfCache(Bitmap keep){Iterator<Map.Entry<String,Bitmap>> it=pdfCache.entrySet().iterator();while((pdfCache.size()>3||pdfCacheBytes>PDF_CACHE_LIMIT)&&it.hasNext()){Map.Entry<String,Bitmap> item=it.next();if(item.getValue()==shownBitmap||item.getValue()==pdfPreviewBitmap||item.getValue()==keep)continue;pdfCacheBytes-=item.getValue().getAllocationByteCount();it.remove();}}
 void putPdf(String key,Bitmap bitmap){Bitmap old=pdfCache.put(key,bitmap);if(old!=null)pdfCacheBytes-=old.getAllocationByteCount();pdfCacheBytes+=bitmap.getAllocationByteCount();trimPdfCache(bitmap);/* Previously displayed bitmaps are left to render-thread-safe GC. */}
 void requestPdf(int index){if(pdfWorker==null||destroyed)return;int width=pdfWidth(),token=++pdfSerial;boolean pair=spread,crop=pdfCrop;String key=pdfKey(index,width,pair,crop);Bitmap hit=pdfCache.get(key);page=index;loading=true;if(hit!=null){presentPdf(index,key,hit,token,true);return;}resetPdfDrag();try{pdfWorker.execute(()->{if(destroyed||token!=pdfSerial)return;Bitmap output=null;try{output=makePdf(index,width,pair,crop);}catch(OutOfMemoryError memory){try{output=makePdf(index,Math.max(360,width/2),pair,crop);}catch(Exception|OutOfMemoryError ignored){}}catch(Exception ignored){}final Bitmap result=output;handler.post(()->{if(destroyed||token!=pdfSerial){if(result!=null)result.recycle();return;}if(result==null){loading=false;page=Math.max(0,pdfShownPage);queuedTurns.clear();updateCounter();new MaterialAlertDialogBuilder(this).setMessage("无法渲染 PDF 页面").setPositiveButton("确认",null).show();return;}presentPdf(index,key,result,token,false);});});}catch(RejectedExecutionException ex){loading=false;}}
 void presentPdf(int index,String key,Bitmap bitmap,int token,boolean cached){if(destroyed||token!=pdfSerial)return;if(!cached)putPdf(key,bitmap);int direction=pdfShownPage<0?0:Integer.compare(index,pdfShownPage);Runnable finish=()->{if(destroyed||token!=pdfSerial)return;resetPdfDrag();shownBitmap=bitmap;trimPdfCache(bitmap);pdfShownPage=index;page=index;image.setImageBitmap(bitmap);if(book.chapter!=index)book.progressAt=System.currentTimeMillis();book.chapter=index;book.readerPage=0;book.readerPages=1;book.scroll=0;book.progressSpan=spread?2:1;loading=false;updateCounter();queueSave();prefetchPdf(token,direction==0?1:direction);scheduleDrain();};
  if(shownBitmap!=null&&direction!=0&&pdfFrame.getWidth()>0){cancelSettle();int w=pdfFrame.getWidth();pdfNeighbor.setImageBitmap(bitmap);pdfPreviewBitmap=bitmap;pdfPreviewPage=index;pdfNeighbor.setVisibility(View.VISIBLE);float from=image.getTranslationX();if(Math.signum(from)!=-direction)from=0;pdfNeighbor.setTranslationX(from+direction*w);ValueAnimator anim=ValueAnimator.ofFloat(from,-direction*w);settleAnimation=anim;anim.setDuration(TurnMotion.settleMs((int)(-direction*w-from),w));anim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.3f));anim.addUpdateListener(a->{if(token==pdfSerial){float x=(Float)a.getAnimatedValue();image.setTranslationX(x);pdfNeighbor.setTranslationX(x+direction*w);}});anim.addListener(new android.animation.AnimatorListenerAdapter(){boolean cancelled;@Override public void onAnimationCancel(android.animation.Animator v){cancelled=true;}@Override public void onAnimationEnd(android.animation.Animator v){if(settleAnimation==anim)settleAnimation=null;if(!cancelled)finish.run();}});anim.start();}else finish.run();}
 void prefetchPdf(int token,int direction){if(pdfWorker==null||shownBitmap==null||shownBitmap.getAllocationByteCount()>PDF_CACHE_LIMIT/2)return;int target=TurnMotion.pdfTarget(pdfShownPage,count(),direction,spread);if(target<0)target=TurnMotion.pdfTarget(pdfShownPage,count(),-direction,spread);if(target<0)return;final int index=target,width=pdfWidth();final boolean pair=spread,crop=pdfCrop;String key=pdfKey(index,width,pair,crop);if(pdfCache.containsKey(key))return;handler.postDelayed(()->{if(destroyed||loading||turnGesture||token!=pdfSerial||pdfCache.containsKey(key))return;try{pdfWorker.execute(()->{if(destroyed||token!=pdfSerial)return;Bitmap bitmap=null;try{bitmap=makePdf(index,width,pair,crop);}catch(Exception|OutOfMemoryError ignored){}Bitmap result=bitmap;handler.post(()->{if(result==null)return;if(destroyed||loading||token!=pdfSerial){result.recycle();return;}putPdf(key,result);});});}catch(RejectedExecutionException ignored){}},80);}

 void loadToc(){
  if(epub==null||tocCatalog!=null||tocLoading||destroyed)return;
  tocLoading=true;
  try{htmlWorker.execute(()->{EpubContents.Catalog result=EpubContents.catalog(epub);handler.post(()->{
   if(destroyed)return;tocLoading=false;tocCatalog=result;tocEntries=result.entries;
   if(ready&&!loading){updateCounter();measureTocAnchors();}
   if(directoryPanel!=null)directoryPanel.refresh(true);
  });});}catch(RejectedExecutionException ignored){tocLoading=false;}
 }
 // Measure real anchors with the same column formula as jumpFragment, once per loaded layout.
 // This does not change the WebView position or expose the book to a network.
 void measureTocAnchors(){
  if(web==null||loading||destroyed||tocEntries==null)return;
  final int generation=++tocMeasureGeneration,token=loadSerial,chapter=page;
  tocScreens.clear();ArrayList<Integer> indices=new ArrayList<>();
  for(int i=0;i<tocEntries.size();i++){EpubContents.Entry e=tocEntries.get(i);if(e.chapter==chapter&&!e.fragment.isEmpty())indices.add(i);}
  measureTocBatch(generation,token,chapter,indices,0);
 }
 void measureTocBatch(int generation,int token,int chapter,List<Integer> indices,int start){
  if(destroyed||web==null||loading||token!=loadSerial||chapter!=page||generation!=tocMeasureGeneration)return;
  if(start>=indices.size()){updateCounter();if(directoryPanel!=null)directoryPanel.refresh(true);return;}
  // Bounded batches avoid a large Javascript transaction on older devices.
  int end=Math.min(indices.size(),start+96);org.json.JSONArray requests=new org.json.JSONArray();
  for(int n=start;n<end;n++){int i=indices.get(n);requests.put(new org.json.JSONArray().put(i).put(tocEntries.get(i).fragment));}
  String js="(function(rows){try{if(location.search!=='?psload="+token+"')return [];var w=Math.max(1,window.innerWidth);return rows.map(function(r){var n=document.getElementById(r[1])||document.getElementsByName(r[1])[0];if(!n)return [r[0],-1];var x=n.getBoundingClientRect().left+window.scrollX;return [r[0],isFinite(x)?Math.max(0,Math.floor(x/w+0.01)):-1];});}catch(e){return [];}})("+requests.toString()+")";
  web.evaluateJavascript(js,value->{if(destroyed||loading||token!=loadSerial||chapter!=page||generation!=tocMeasureGeneration)return;
   try{org.json.JSONArray rows=new org.json.JSONArray(value);for(int i=0;i<rows.length();i++){org.json.JSONArray row=rows.optJSONArray(i);if(row!=null){int ix=row.optInt(0,-1),at=row.optInt(1,-1);if(ix>=0&&ix<tocEntries.size()&&at>=0)tocScreens.put(ix,Math.min(at,Math.max(0,screens-1)));}}}catch(Exception ignored){}
   updateCounter();measureTocBatch(generation,token,chapter,indices,end);
  });
 }
 void chapterMenu(){if(!ready||destroyed)return;loadToc();if(directoryPanel!=null){directoryPanel.refresh(false);return;}directoryPanel=new DirectoryPanel();directoryPanel.open();}
 void chooseToc(EpubContents.Entry e){
  if(e.chapter==page&&!loading){queuedTurns.clear();if(e.fragment.isEmpty()){setScreen(0);queueSave();}else jumpFragment(e.fragment,loadSerial);}
  else navigateChapter(e.chapter,e.fragment);
 }
 String bookmarkLocation(Mark m){
  if(epub==null)return "第 "+(m.chapter+1)+" 页";
  Map<Integer,Integer> positions=m.chapter==page?tocScreens:Collections.emptyMap();
  int labelScreen=m.chapter==page?Math.round(m.fraction*Math.max(0,screens-1)):m.screen;String title=ChapterLabels.title(tocCatalog,m.chapter,labelScreen,positions);return title+" · 第 "+(m.screen+1)+" 页";
 }
 // Native rounded bottom sheet; ListView virtualizes very long tables of contents.
 final class DirectoryPanel {
  final com.google.android.material.bottomsheet.BottomSheetDialog dialog=new com.google.android.material.bottomsheet.BottomSheetDialog(ReaderActivity.this);
  final LinearLayout panel=new LinearLayout(ReaderActivity.this);final ListView list=new ListView(ReaderActivity.this);
  final TextView directoryTab=text("目录",15),bookmarkTab=text("书签",15),subtitle=text("",12),command=text("跳转",14);
  final ArrayList<Mark> bookmarks=new ArrayList<>();boolean marks=false;int selected=-1;boolean initialScroll=true;
  GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
  TextView buttonText(String label,int size){TextView v=text(label,size);v.setGravity(Gravity.CENTER);v.setTextColor(0xff365cad);v.setTypeface(Typeface.create("sans-serif-medium",0));v.setBackground(rounded(0xffedf2f9,18));return v;}
  void open(){
   panel.setOrientation(1);panel.setPadding(dp(16),dp(10),dp(16),dp(10));GradientDrawable bg=new GradientDrawable();bg.setColor(0xfffafbfe);bg.setCornerRadii(new float[]{dp(28),dp(28),dp(28),dp(28),0,0,0,0});panel.setBackground(bg);
   View grip=new View(ReaderActivity.this);grip.setBackground(rounded(0xffc5cdd9,3));LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(34),dp(4));gp.gravity=Gravity.CENTER;gp.bottomMargin=dp(9);panel.addView(grip,gp);
   LinearLayout header=new LinearLayout(ReaderActivity.this);header.setGravity(Gravity.CENTER_VERTICAL);TextView title=text(book.title,19);title.setTextColor(0xff1c2638);title.setTypeface(Typeface.create("sans-serif-medium",0));title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView close=buttonText("关闭",14);close.setOnClickListener(v->dialog.dismiss());header.addView(close,new LinearLayout.LayoutParams(dp(54),dp(38)));panel.addView(header,new LinearLayout.LayoutParams(-1,dp(45)));
   subtitle.setTextColor(0xff657185);subtitle.setSingleLine(true);subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);panel.addView(subtitle,new LinearLayout.LayoutParams(-1,dp(25)));
   LinearLayout tabs=new LinearLayout(ReaderActivity.this);tabs.setPadding(dp(3),dp(3),dp(3),dp(3));tabs.setBackground(rounded(0xffe9edf4,22));for(TextView v:new TextView[]{directoryTab,bookmarkTab}){v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.create("sans-serif-medium",0));tabs.addView(v,new LinearLayout.LayoutParams(0,dp(40),1));}directoryTab.setOnClickListener(v->switchTab(false));bookmarkTab.setOnClickListener(v->switchTab(true));panel.addView(tabs,new LinearLayout.LayoutParams(-1,dp(46)));
   list.setDivider(null);list.setDividerHeight(0);list.setCacheColorHint(Color.TRANSPARENT);list.setSelector(android.R.color.transparent);list.setPadding(0,dp(7),0,dp(4));list.setClipToPadding(false);list.setAdapter(adapter);list.setOnItemClickListener((a,v,index,id)->click(index));panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
   command.setGravity(Gravity.CENTER);command.setTextColor(0xff365cad);command.setTypeface(Typeface.create("sans-serif-medium",0));command.setBackground(rounded(0xffe7effc,20));command.setOnClickListener(v->{if(marks){if(!loading){addBookmark();refresh(true);}}else{dialog.dismiss();jump();}});panel.addView(command,new LinearLayout.LayoutParams(-1,dp(45)));
   dialog.setContentView(panel);dialog.setOnDismissListener(d->{if(directoryPanel==this)directoryPanel=null;});dialog.setOnShowListener(d->{FrameLayout sheet=dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);if(sheet!=null){sheet.setBackgroundColor(Color.TRANSPARENT);int h=Math.min(dp(630),Math.max(dp(300),Math.round(getResources().getDisplayMetrics().heightPixels*.84f)));sheet.getLayoutParams().height=h;sheet.requestLayout();com.google.android.material.bottomsheet.BottomSheetBehavior<FrameLayout> behavior=com.google.android.material.bottomsheet.BottomSheetBehavior.from(sheet);behavior.setSkipCollapsed(true);behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);}refresh(true);});dialog.show();
  }
  void switchTab(boolean bookmark){if(marks==bookmark)return;marks=bookmark;initialScroll=true;refresh(true);}
  void refresh(boolean scroll){
   bookmarks.clear();if(marks){for(Mark m:Mark.all(book))if("bookmark".equals(m.type))bookmarks.add(m);bookmarks.sort(Comparator.comparingInt((Mark m)->m.chapter).thenComparingInt(m->m.screen));}
   selected=marks?-1:epub==null?Math.max(0,page):ChapterLabels.current(tocEntries,page,screen,tocScreens);
   int scrollTarget=selected;if(!marks&&scrollTarget<0&&tocEntries!=null)for(int i=0;i<tocEntries.size();i++){if(tocEntries.get(i).chapter==page){scrollTarget=i;break;}}
   styleTab(directoryTab,!marks);styleTab(bookmarkTab,marks);command.setText(marks?"添加当前位置书签":epub==null?"输入页码":"输入章节");
   subtitle.setText(marks?bookmarks.size()+" 个书签":epub==null?"PDF · "+count()+" 页（无可用大纲）":tocEntries==null?"正在读取目录…":tocEntries.size()+" 项 · "+currentTitle());
   adapter.notifyDataSetChanged();if(!marks&&scrollTarget>=0&&(scroll||initialScroll)){final int target=scrollTarget;list.post(()->{if(directoryPanel==this&&!marks)list.setSelection(Math.max(0,target-1));});initialScroll=false;}
  }
  void styleTab(TextView t,boolean enabled){t.setTextColor(enabled?0xff365cad:0xff657185);t.setBackground(rounded(enabled?0xffffffff:0xffe9edf4,20));t.setSelected(enabled);}
  int rows(){return marks?Math.max(1,bookmarks.size()):epub==null?Math.max(1,count()):tocEntries==null?1:Math.max(1,tocEntries.size());}
  void click(int i){if(marks){if(i>=bookmarks.size()||loading)return;Mark m=bookmarks.get(i);dialog.dismiss();jumpMark(m);return;}if(epub==null){if(i<count()&&!loading){dialog.dismiss();if(i!=page)move(i-page);}return;}if(tocEntries==null||i>=tocEntries.size())return;EpubContents.Entry e=tocEntries.get(i);dialog.dismiss();chooseToc(e);}
  final BaseAdapter adapter=new BaseAdapter(){
   public int getCount(){return rows();}public Object getItem(int i){return i;}public long getItemId(int i){return i;}
   public View getView(int i,View old,android.view.ViewGroup parent){
    LinearLayout outer=new LinearLayout(ReaderActivity.this);outer.setPadding(0,dp(3),0,dp(3));TextView row=text("",15);
    row.setMinHeight(dp(48));row.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);row.setMaxLines(2);row.setEllipsize(android.text.TextUtils.TruncateAt.END);
    String label;int depth=0;boolean current=!marks&&i==selected,empty=false;
    if(marks){empty=bookmarks.isEmpty();label=empty?"暂无书签，点击下方添加。":bookmarkLocation(bookmarks.get(i));}
    else if(epub==null){label="第 "+(i+1)+" 页";}else if(tocEntries==null||tocEntries.isEmpty()){empty=true;label=tocLoading?"正在读取章节名称…":"暂无可显示目录";}else{EpubContents.Entry e=tocEntries.get(i);label=e.title;depth=Math.min(3,e.depth);}
    row.setPadding(dp(14+depth*12),dp(9),dp(14),dp(9));row.setText(label);row.setTextColor(current?0xff365cad:empty?0xff657185:0xff1c2638);row.setTypeface(Typeface.create(current?"sans-serif-medium":"sans-serif",0));row.setSelected(current);row.setBackground(rounded(current?0xffe4edff:0xfff0f3f8,16));outer.addView(row,new LinearLayout.LayoutParams(-1,-2));return outer;
   }
  };
 }
  /** One lightweight progress background; no bitmap, shader or expensive layout on drag. */
 final class PillProgressDrawable extends android.graphics.drawable.Drawable{
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF box=new RectF();final Path clip=new Path();double progress=0;
  void fraction(double v){progress=BookProgress.clamp(v);invalidateSelf();}
  @Override public void draw(Canvas c){android.graphics.Rect bounds=getBounds();box.set(bounds.left,bounds.top,bounds.right,bounds.bottom);float radius=box.height()/2f;paint.setStyle(Paint.Style.FILL);paint.setColor(0xffedf0f5);c.drawRoundRect(box,radius,radius,paint);if(progress>0){clip.reset();clip.addRoundRect(box,radius,radius,Path.Direction.CW);int save=c.save();c.clipPath(clip);paint.setColor(0xff9abcf9);c.drawRect(box.left,box.top,(float)(box.left+box.width()*progress),box.bottom,paint);c.restoreToCount(save);}paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));paint.setColor(0xffdce3ef);box.inset(.5f,.5f);c.drawRoundRect(box,radius,radius,paint);}
  @Override public void setAlpha(int alpha){}@Override public void setColorFilter(ColorFilter filter){}@Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }
 final class ProgressPill extends LinearLayout{
  final PillProgressDrawable fill=new PillProgressDrawable();final int slop=ViewConfiguration.get(ReaderActivity.this).getScaledTouchSlop();
  double committed=0;float startX,startY;boolean eligible=false,scrubbing=false;ValueAnimator progressAnimator;
  ProgressPill(){super(ReaderActivity.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setBaselineAligned(false);setPadding(dp(4),dp(3),dp(4),dp(3));setBackground(fill);}
  void stopAnimation(){if(progressAnimator!=null){progressAnimator.cancel();progressAnimator=null;}}
  void setCommitted(double value,boolean animate){committed=BookProgress.clamp(value);if(scrubbing)return;stopAnimation();if(animate&&isShown()&&Math.abs(committed-fill.progress)>.0001){progressAnimator=ValueAnimator.ofFloat((float)fill.progress,(float)committed);progressAnimator.setDuration(130);progressAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());progressAnimator.addUpdateListener(a->fill.fraction((Float)a.getAnimatedValue()));progressAnimator.start();}else fill.fraction(committed);displayPercent(committed,false);}
  void cancelScrub(){boolean had=scrubbing;eligible=false;scrubbing=false;stopAnimation();fill.fraction(committed);if(had)displayPercent(committed,false);}
  double preview(float x){return BookProgress.dragFraction(x,prev.getRight(),next.getLeft());}
  boolean canScrub(){return controls&&ready&&!loading&&!destroyed&&!selectionActive&&prev!=null&&next!=null;}
  @Override public boolean onInterceptTouchEvent(MotionEvent e){
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:eligible=canScrub()&&e.getX()>=prev.getRight()&&e.getX()<=next.getLeft();scrubbing=false;startX=e.getX();startY=e.getY();return false;
    case MotionEvent.ACTION_POINTER_DOWN:eligible=false;return false;
    case MotionEvent.ACTION_MOVE:if(eligible&&canScrub()&&BookProgress.horizontalScrub(e.getX()-startX,e.getY()-startY,slop)){scrubbing=true;stopAnimation();getParent().requestDisallowInterceptTouchEvent(true);double f=preview(e.getX());fill.fraction(f);displayPercent(f,true);return true;}return false;
    case MotionEvent.ACTION_CANCEL:eligible=false;return false;
    default:return false;
   }
  }
  @Override public boolean onTouchEvent(MotionEvent e){
   if(!scrubbing)return super.onTouchEvent(e);
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_MOVE:if(canScrub()){double f=preview(e.getX());fill.fraction(f);displayPercent(f,true);}else cancelScrub();return true;
    case MotionEvent.ACTION_UP:double value=preview(e.getX());boolean commit=canScrub();cancelScrub();if(commit)seekBook(value);getParent().requestDisallowInterceptTouchEvent(false);return true;
    case MotionEvent.ACTION_POINTER_DOWN:
    case MotionEvent.ACTION_CANCEL:cancelScrub();getParent().requestDisallowInterceptTouchEvent(false);return true;
    default:return true;
   }
  }
 }
 void fillArrow(TextView arrow,Runnable r,String description){arrow.setTextSize(28);arrow.setTypeface(Typeface.create("sans-serif-medium",0));arrow.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff95a2b6,0xff1c2638}));arrow.setBackground(chromeRounded(0xfff5f7fb,24));arrow.setContentDescription(description);arrow.setOnClickListener(v->r.run());}
 void displayPercent(double ratio,boolean preview){if(percentButton!=null){String value=BookProgress.percent(ratio,epub==null);percentButton.setText(preview?"↦ "+value:value);percentButton.setContentDescription((preview?"预览位置：":"整本阅读进度：")+value+"；点击输入跳转，横向拖动跳转");}}
 void seekBook(double ratio){
  if(!ready||loading||destroyed)return;queuedTurns.clear();cancelSettle();requestedFragment="";chapterSlide=0;
  if(epub==null){int target=BookProgress.pdfAt(ratio,count(),spread?2:1);if(target!=page)move(target-page);return;}
  BookProgress.Target target=BookProgress.epubAt(ratio,count());
  record();if(target.chapter==page){screens=web.pageTotal();setScreen(BookProgress.screenAt(target.within,screens));queueSave();return;}
  page=target.chapter;pendingScreen=0;pendingFraction=-1;pendingBookWithin=target.within;legacyRestore=false;show(0);
 }

 void jump(){
  if(!ready||loading)return;
  EditText n=new EditText(this);n.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);n.setText(Integer.toString(page+1));n.selectAll();
  new MaterialAlertDialogBuilder(this).setTitle((epub==null?"跳转页码":"跳转章节")+" (1–"+count()+")").setView(n).setNegativeButton("取消",null).setPositiveButton("跳转",(d,w)->{
    try{int target=Integer.parseInt(n.getText().toString());if(target>=1&&target<=count()){move(target-1-page);return;}}catch(NumberFormatException ignored){}
    Toast.makeText(this,"请输入范围内的数字",Toast.LENGTH_SHORT).show();
  }).show();
 }
 void move(int delta){if(!ready||loading||page+delta<0||page+delta>=count())return;requestedFragment="";record();page+=delta;screen=0;screens=1;pendingScreen=0;pendingFraction=-1;pendingBookWithin=-1;legacyRestore=false;show(0);}
 Spinner choice(LinearLayout l,String title,String[] values,int selected){TextView caption=text(title,14);caption.setPadding(0,dp(12),0,dp(4));l.addView(caption);Spinner spinner=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);spinner.setAdapter(adapter);spinner.setSelection(ReaderMath.clamp(selected,0,values.length-1));l.addView(spinner,-1,dp(48));return spinner;}
 void layoutDialog(){if(!ready||loading)return;ScrollView scroll=new ScrollView(this);LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(20),dp(10),dp(20),dp(10));scroll.addView(form);TextView sample=text(epub!=null?"阅读排版 · 自定义":"PDF · 固定版式",20);sample.setPadding(dp(16),dp(16),dp(16),dp(16));sample.setGravity(Gravity.CENTER);sample.setTextColor(0xff365cad);form.addView(sample);MaterialButton pageInfoSettings=button("阅读页信息（四角）",this::pageInfoDialog);form.addView(pageInfoSettings,new LinearLayout.LayoutParams(-1,dp(48)));
 CheckBox doublePage=new CheckBox(this);doublePage.setText("双页阅读（适合横屏）");doublePage.setChecked(spread);form.addView(doublePage);CheckBox crop=new CheckBox(this);crop.setText("自动裁去 PDF 白边");crop.setChecked(pdfCrop);if(epub==null)form.addView(crop);
 CheckBox custom=new CheckBox(this);custom.setText("手动排版（覆盖原书字体设置）");custom.setChecked(manual);if(epub!=null)form.addView(custom);LinearLayout typography=new LinearLayout(this);typography.setOrientation(1);if(epub!=null)form.addView(typography);SeekBar fs=slider(typography,"字号",font,12,36),ln=slider(typography,"行距 (%)",line,110,260),mg=slider(typography,"页边距",margin,0,48),pg=slider(typography,"段落间距 (%)",paragraph,0,180),ls=slider(typography,"字间距 (%)",letter,0,20);Spinner ff=choice(typography,"字体",new String[]{"衬线","无衬线","等宽","系统默认"},family),ta=choice(typography,"对齐",new String[]{"原书","左对齐","两端对齐"},align);CheckBox thick=new CheckBox(this);thick.setText("阅读文字加粗");thick.setChecked(bold);typography.addView(thick);
 SeekBar edge=slider(form,"两侧点击区域宽度 (%)",tapWidth,10,33);String[] actions={"上一页","显示/隐藏工具栏","下一页","无操作"};Spinner left=choice(form,"左侧点击",actions,tapLeft),center=choice(form,"中间点击",actions,tapCenter),right=choice(form,"右侧点击",actions,tapRight);TextView hint=text("左右滑动始终可翻页。若关闭中间工具栏动作，可按 Android 返回键退出阅读。",12);form.addView(hint);
 new MaterialAlertDialogBuilder(this).setTitle("阅读设置").setView(scroll).setNegativeButton("取消",null).setPositiveButton("应用",(d,w)->{queuedTurns.clear();cancelSettle();pendingBookWithin=-1;pendingFraction=(float)screen/Math.max(1,screens-1);manual=custom.isChecked();font=fs.getProgress()+12;line=ln.getProgress()+110;margin=mg.getProgress();paragraph=pg.getProgress();letter=ls.getProgress();family=ff.getSelectedItemPosition();align=ta.getSelectedItemPosition();bold=thick.isChecked();spread=doublePage.isChecked();pdfCrop=crop.isChecked();if(epub==null){pdfSerial++;resetPdfDrag();pdfCache.clear();pdfCacheBytes=0;}tapWidth=edge.getProgress()+10;tapLeft=left.getSelectedItemPosition();tapCenter=center.getSelectedItemPosition();tapRight=right.getSelectedItemPosition();if(tapLeft!=1&&tapCenter!=1&&tapRight!=1){tapCenter=1;Toast.makeText(this,"已保留中间工具栏入口",Toast.LENGTH_SHORT).show();}getSharedPreferences("reading",0).edit().putBoolean("manual",manual).putInt("font",font).putInt("line",line).putInt("margin",margin).putInt("paragraph",paragraph).putInt("letter",letter).putInt("family",family).putInt("align",align).putBoolean("bold",bold).putBoolean("spread",spread).putBoolean("pdfCrop",pdfCrop).putInt("tapWidth",tapWidth).putInt("tapLeft",tapLeft).putInt("tapCenter",tapCenter).putInt("tapRight",tapRight).apply();show(0);}).show();}
 void tap(float fraction){int zone=ReaderMath.zone(fraction,tapWidth),action=zone==0?tapLeft:zone==1?tapCenter:tapRight;if(action==0)turn(-1);else if(action==1)toggleControls();else if(action==2)turn(1);}
 SeekBar slider(LinearLayout l,String label,int value,int min,int max){TextView t=text(label+" · "+value,14);t.setPadding(0,dp(10),0,0);l.addView(t);SeekBar s=new SeekBar(this);s.setMax(max-min);s.setProgress(value-min);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean u){t.setText(label+" · "+(p+min));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});l.addView(s);return s;}
 boolean hasChapterMarks(){for(Mark m:Mark.all(book))if(m.chapter==page&&m.start>=0&&m.end>m.start&&!m.quote.isEmpty())return true;return false;}
 void tapReaderWeb(float x,float y){
  if(web==null||loading){tap(x/Math.max(1,web==null?1:web.getWidth()));scheduleDrain();return;}
  final int token=loadSerial,origin=screen,chapter=page;final float fx=x/Math.max(1,web.getWidth()),fy=y/Math.max(1,web.getHeight());
  String js="(function(x,y){try{var a=document.elementFromPoint(x*window.innerWidth,y*window.innerHeight);while(a&&a.nodeType!==9&&(!a.tagName||a.tagName.toLowerCase()!=='a'))a=a.parentNode;if(!a||!a.getAttribute||!a.getAttribute('href'))return null;var u=new URL(a.getAttribute('href'),location.href);var typ=(a.getAttribute('epub:type')||'')+' '+(a.getAttribute('role')||'')+' '+(a.getAttribute('class')||'');var ref=/(^|\\s)(noteref|doc-noteref|footnote-ref|footnote_ref|footnoteref|endnote-ref|endnoteref|note-ref|fnref|duokan-footnote)(\\s|$)/i.test(typ);var p=a.parentElement;if(p)ref=ref||/(^|\\s)(noteref|doc-noteref)(\\s|$)/i.test((p.getAttribute('epub:type')||'')+' '+(p.getAttribute('role')||''));return [u.href,ref,a.id||a.getAttribute('name')||''];}catch(ignore){return null;}})(XX,YY)".replace("XX",String.valueOf(fx)).replace("YY",String.valueOf(fy));
  web.evaluateJavascript(js,value->{if(destroyed||loading||token!=loadSerial||screen!=origin||page!=chapter||turnGesture)return;try{if(value!=null&&!value.equals("null")){org.json.JSONArray link=new org.json.JSONArray(value);String raw=link.optString(0,"");if(!raw.isEmpty()&&raw.length()<=8192){Uri u=Uri.parse(raw);if(localReaderUri(u))openReaderLink(u,link.optBoolean(1,false),link.optString(2,""));return;}}}catch(Exception ignored){}tap(fx);scheduleDrain();});
 }
 void installNoteLinks(int token){
  if(web==null||destroyed||loading||token!=loadSerial)return;
  String js="(function(token){if(location.search!=='?psload='+token)return false; if(window.__psNoteClickToken===token)return true;window.__psNoteClickToken=token;document.addEventListener('click',function(e){try{if(e.defaultPrevented||e.button!==0||e.ctrlKey||e.metaKey||e.altKey||e.shiftKey)return;var a=e.target;while(a&&a.nodeType!==9&&(!a.tagName||a.tagName.toLowerCase()!=='a'))a=a.parentNode;if(!a||!a.getAttribute)return;var raw=a.getAttribute('href');if(!raw)return;var u=new URL(raw,location.href);if(u.origin!=='https://reader.local'||!u.hash||u.hash==='#')return;var typ=(a.getAttribute('epub:type')||'')+' '+(a.getAttribute('role')||'')+' '+(a.getAttribute('class')||'');var explicit=/(^|\\s)(noteref|doc-noteref|footnote-ref|footnote_ref|footnoteref|endnote-ref|endnoteref|note-ref|fnref|duokan-footnote)(\\s|$)/i.test(typ);var parent=a.parentElement;if(parent){var p=(parent.getAttribute('epub:type')||'')+' '+(parent.getAttribute('role')||'');explicit=explicit||/(^|\\s)(noteref|doc-noteref)(\\s|$)/i.test(p);}var ref=a.id||a.getAttribute('name')||'';if(ref.length>256)ref='';e.preventDefault();e.stopImmediatePropagation();location.href='https://reader.local/.ps-reader-footnote?token='+encodeURIComponent(token)+'&ref='+encodeURIComponent(ref)+'&explicit='+(explicit?'1':'0')+'&target='+encodeURIComponent(u.href); }catch(ignore){}},true);return true;})(TOKEN)".replace("TOKEN",String.valueOf(token));
  web.evaluateJavascript(js,null);
 }
 boolean localReaderUri(Uri u){return u!=null&&"https".equals(u.getScheme())&&"reader.local".equals(u.getHost())&&u.getPort()==-1&&u.getUserInfo()==null&&u.getPath()!=null&&u.getPath().startsWith("/");}
 void routeFootnote(Uri route){
  if(destroyed||loading||epub==null)return;try{
   if(Integer.parseInt(route.getQueryParameter("token"))!=loadSerial)return;
   String target=route.getQueryParameter("target"),ref=route.getQueryParameter("ref");if(target==null||target.length()>8192)return;
   // The bridge is a main-frame same-origin navigation only; no script interface and no network.
   Uri u=Uri.parse(target);if(!localReaderUri(u)||"/.ps-reader-footnote".equals(u.getPath()))return;
   openReaderLink(u,"1".equals(route.getQueryParameter("explicit")),ref==null||ref.length()>256?"":ref);
  }catch(Exception ignored){}
 }
 void openReaderLink(Uri u,boolean explicit,String ref){
  try{
   if(destroyed||epub==null||!localReaderUri(u))return;
   File target=Epub.safe(epub.root,u.getPath().substring(1));int idx=epub.chapters.indexOf(target);String fragment=u.getFragment();
   if(fragment==null||fragment.isEmpty()){if(idx>=0)followReaderLink(idx,fragment);return;}
   if(loading)return;final int token=loadSerial,origin=screen,originChapter=page,request=++noteRequestSerial;final File epubRoot=epub.root;
   try{htmlWorker.execute(()->{EpubFootnotes.Result result=EpubFootnotes.read(epubRoot,target,fragment,explicit,ref);
    handler.post(()->{if(destroyed||!foregroundReading||loading||token!=loadSerial||origin!=screen||originChapter!=page||request!=noteRequestSerial||turnGesture)return;
     if(result.note){showFootnote(result,idx,fragment);}else if(idx>=0)followReaderLink(idx,fragment);
    });});}catch(RejectedExecutionException ignored){}
  }catch(Exception ignored){}
 }
 void followReaderLink(int idx,String fragment){if(idx==page&&!loading&&fragment!=null&&!fragment.isEmpty()){jumpFragment(fragment,loadSerial);return;}navigateChapter(idx,fragment);}
 void showFootnote(EpubFootnotes.Result result,int idx,String fragment){
  if(destroyed||loading||!foregroundReading)return;
  if(noteDialog!=null&&noteDialog.isShowing())noteDialog.dismiss();
  TextView body=text(result.found?result.text+(result.truncated?"\n\n（注释过长，仅显示前部分。）":""):"未能读取这条注释。你仍在原来的阅读位置。",16);body.setTextColor(0xff1c2638);body.setTextIsSelectable(true);body.setLineSpacing(dp(4),1.15f);body.setPadding(dp(20),dp(6),dp(20),dp(10));
  final int maxHeight=Math.min(dp(330),Math.round(getResources().getDisplayMetrics().heightPixels*.45f));
  ScrollView scroll=new ScrollView(this){@Override protected void onMeasure(int w,int h){int cap=MeasureSpec.getMode(h)==MeasureSpec.UNSPECIFIED?maxHeight:Math.min(maxHeight,MeasureSpec.getSize(h));super.onMeasure(w,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST));}};
  scroll.setFillViewport(false);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
  MaterialAlertDialogBuilder builder=new MaterialAlertDialogBuilder(this).setTitle("注释").setView(scroll).setPositiveButton("关闭",null);
  if((!result.found||result.truncated)&&idx>=0)builder.setNeutralButton("查看原处",(d,w)->followReaderLink(idx,fragment));
  noteDialog=builder.create();noteDialog.setOnDismissListener(d->noteDialog=null);noteDialog.show();
 }
 void navigateChapter(int chapter,String fragment){if(chapter<0||chapter>=count())return;record();cancelSettle();queuedTurns.clear();chapterSlide=0;page=chapter;pendingScreen=0;pendingFraction=-1;pendingBookWithin=-1;legacyRestore=false;requestedFragment=fragment==null?"":fragment;show(0);}
 void jumpFragment(String fragment,int token){if(fragment==null||fragment.isEmpty()||web==null||loading||token!=loadSerial)return;final int origin=screen;String quoted=org.json.JSONObject.quote(fragment);String js="(function(id){try{var n=document.getElementById(id)||document.getElementsByName(id)[0];if(!n)return -1;return Math.max(0,Math.floor((n.getBoundingClientRect().left+window.scrollX)/Math.max(1,window.innerWidth)+0.01));}catch(e){return -1;}})("+quoted+")";web.evaluateJavascript(js,value->{if(destroyed||loading||token!=loadSerial||turnGesture||screen!=origin)return;try{int target=Integer.parseInt(value);if(target>=0){setScreen(target);queueSave();}}catch(Exception ignored){}});}
 void markMenu(){if(loading){Toast.makeText(this,"正在显示页面",Toast.LENGTH_SHORT).show();return;}new MaterialAlertDialogBuilder(this).setTitle("书签与摘录").setItems(new String[]{"添加当前位置书签","添加当前位置笔记","本书全部摘录"},(d,w)->{if(w==0)addBookmark();else if(w==1)noteDialog(newMark("note",-1,-1,""));else showBookMarks();}).setNegativeButton("关闭",null).show();}
 Mark newMark(String type,int start,int end,String quote){return new Mark(type,page,screen,(float)screen/Math.max(1,screens-1),start,end,quote,"");}
 void addBookmark(){for(Mark m:Mark.all(book))if(m.type.equals("bookmark")&&m.chapter==page&&m.screen==screen){Toast.makeText(this,"当前位置已有书签",Toast.LENGTH_SHORT).show();return;}saveMark(newMark("bookmark",-1,-1,""));}
 boolean persistMark(Mark m){boolean exists=false;for(Mark old:Mark.all(book))if(old.id.equals(m.id))exists=true;if(!exists&&book.marks.length()>=500){Toast.makeText(this,"本书摘录数量已达到上限",Toast.LENGTH_SHORT).show();return false;}org.json.JSONArray old=book.marks;Mark.update(book,m);try{store.save();refreshMarks();return true;}catch(Exception e){book.marks=old;Toast.makeText(this,"保存摘录失败 · "+e.getMessage(),Toast.LENGTH_LONG).show();return false;}}
 void saveMark(Mark m){if(persistMark(m))Toast.makeText(this,"已保存"+m.title(),Toast.LENGTH_SHORT).show();}
 void noteDialog(Mark m){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(20),0,dp(20),0);if(!m.quote.isEmpty()){TextView q=text(m.quote,14);box.addView(q);}EditText note=new EditText(this);note.setHint("输入笔记");note.setText(m.note);note.setMinLines(3);note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3000)});box.addView(note);new MaterialAlertDialogBuilder(this).setTitle("笔记").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{String n=note.getText().toString().trim();if(n.isEmpty()){Toast.makeText(this,"笔记不能为空",Toast.LENGTH_SHORT).show();return;}m.note=n;m.type="note";saveMark(m);}).show();}
 void showBookMarks(){ArrayList<Mark> marks=Mark.all(book);if(marks.isEmpty()){new MaterialAlertDialogBuilder(this).setMessage("还没有摘录。长按 EPUB 正文选择文字后可划线或写笔记；PDF 可在当前位置记录笔记或书签。").setPositiveButton("知道了",null).show();return;}String[] rows=new String[marks.size()];for(int i=0;i<rows.length;i++)rows[i]=marks.get(i).summary();new MaterialAlertDialogBuilder(this).setTitle("本书摘录 · "+rows.length+" 条").setItems(rows,(d,w)->markDetail(marks.get(w))).setNegativeButton("关闭",null).show();}
 void markDetail(Mark m){new MaterialAlertDialogBuilder(this).setTitle(m.title()).setMessage((m.quote.isEmpty()?"":m.quote+"\n\n")+(m.note.isEmpty()?"":m.note+"\n\n")+"第 "+(m.chapter+1)+(epub!=null?" 章":" 页")).setPositiveButton("跳转到位置",(d,w)->jumpMark(m)).setNeutralButton("管理",(d,w)->markActions(m)).setNegativeButton("关闭",null).show();}
 void markActions(Mark m){new MaterialAlertDialogBuilder(this).setTitle(m.title()).setItems(new String[]{"编辑笔记","复制摘录","删除摘录"},(d,w)->{if(w==0)noteDialog(m);else if(w==1){android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cb.setPrimaryClip(android.content.ClipData.newPlainText("页间摘录",m.quote+"\n"+m.note));Toast.makeText(this,"已复制",Toast.LENGTH_SHORT).show();}else new MaterialAlertDialogBuilder(this).setTitle("删除此摘录？").setNegativeButton("取消",null).setPositiveButton("删除",(x,y)->{org.json.JSONArray old=book.marks;Mark.remove(book,m.id);try{store.save();refreshMarks();}catch(Exception e){book.marks=old;Toast.makeText(this,"删除摘录失败",Toast.LENGTH_SHORT).show();}}).show();}).setNegativeButton("关闭",null).show();}
 void jumpMark(Mark m){if(!ready||loading||m.chapter<0||m.chapter>=count())return;record();requestedFragment="";page=m.chapter;pendingScreen=m.screen;pendingFraction=m.fraction;pendingBookWithin=-1;legacyRestore=false;screen=0;screens=1;queuedTurns.clear();show(0);}
 @Override public void onActionModeStarted(android.view.ActionMode mode){super.onActionModeStarted(mode);if(web==null||loading)return;selectionActive=true;turnGesture=false;android.view.Menu menu=mode.getMenu();menu.add("划线").setOnMenuItemClickListener(item->{captureSelection(false,mode);return true;});menu.add("写笔记").setOnMenuItemClickListener(item->{captureSelection(true,mode);return true;});}
 @Override public void onActionModeFinished(android.view.ActionMode mode){selectionActive=false;turnGesture=false;scheduleDrain();super.onActionModeFinished(mode);}
 void captureSelection(boolean note,android.view.ActionMode mode){if(web==null||loading)return;final int selectedChapter=page,selectedSerial=loadSerial,selectedScreen=screen;String js="(function(){try{if(location.search!=='?psload="+selectedSerial+"')return null;var s=window.getSelection();if(!s||s.rangeCount===0||s.isCollapsed)return null;var r=s.getRangeAt(0);if(!document.body.contains(r.startContainer)||!document.body.contains(r.endContainer))return null;var before=document.createRange();before.selectNodeContents(document.body);before.setEnd(r.startContainer,r.startOffset);var q=r.toString();return {quote:q,start:before.toString().length,end:before.toString().length+q.length};}catch(e){return null;}})()";web.evaluateJavascript(js,value->{mode.finish();if(page!=selectedChapter||loadSerial!=selectedSerial||screen!=selectedScreen||web==null||loading)return;try{org.json.JSONObject q=new org.json.JSONObject(value);String quote=q.optString("quote","");int start=q.optInt("start",-1),end=q.optInt("end",-1);if(quote.trim().isEmpty()||quote.length()>4000||start<0||end-start!=quote.length())throw new IllegalArgumentException();Mark m=newMark(note?"note":"highlight",start,end,quote);if(note)noteDialog(m);else saveMark(m);}catch(Exception e){Toast.makeText(this,"请重新选择正文（最多 4000 字）",Toast.LENGTH_SHORT).show();}});}
 void refreshMarks(){if(web==null||loading)return;org.json.JSONArray ranges=new org.json.JSONArray();for(Mark m:Mark.all(book))if(m.chapter==page&&m.start>=0&&m.end>m.start&&!m.quote.isEmpty())try{ranges.put(new org.json.JSONObject().put("start",m.start).put("end",m.end).put("quote",m.quote));}catch(Exception ignored){}
 String json=ranges.toString();String js="(function(ranges){try{if(location.search!=='?psload="+loadSerial+"')return;var b=document.body;if(!b)return;Array.from(b.querySelectorAll('span[data-ps-reader-highlight]')).forEach(function(s){var p=s.parentNode;while(s.firstChild)p.insertBefore(s.firstChild,s);p.removeChild(s);p.normalize();});var w=document.createTreeWalker(b,NodeFilter.SHOW_TEXT),nodes=[],n,full='';while(n=w.nextNode()){nodes.push({n:n,s:full.length,e:full.length+n.length});full+=n.data;}var valid=ranges.filter(function(r){return r.start>=0&&r.end<=full.length&&full.slice(r.start,r.end)===r.quote;}).sort(function(a,b){return a.start-b.start;});var merged=[];valid.forEach(function(r){var p=merged[merged.length-1];if(p&&r.start<=p.end)p.end=Math.max(p.end,r.end);else merged.push({start:r.start,end:r.end});});for(var i=nodes.length-1;i>=0;i--){var o=nodes[i];if(o.n.parentElement&&o.n.parentElement.closest('script,style,textarea'))continue;for(var j=merged.length-1;j>=0;j--){var a=merged[j],lo=Math.max(o.s,a.start),hi=Math.min(o.e,a.end);if(lo>=hi)continue;var range=document.createRange();range.setStart(o.n,lo-o.s);range.setEnd(o.n,hi-o.s);var span=document.createElement('span');span.setAttribute('data-ps-reader-highlight','1');range.surroundContents(span);}}}catch(e){}})("+json+")";web.evaluateJavascript(js,null);}
 void record(){if(!ready||active==0)return;long now=SystemClock.elapsedRealtime(),delta=(now-active)/1000;if(delta<=0)return;active+=delta*1000;long ended=System.currentTimeMillis();ReadingIntervals.record(book,ended-delta*1000L,ended,delta);}
 void queueSave(){handler.removeCallbacks(delayedSave);if(foregroundReading&&!destroyed)handler.postDelayed(delayedSave,650);}
 void saveCatalog(){handler.removeCallbacks(delayedSave);try{store.save();}catch(Exception ignored){}}
 void save(){if(!ready)return;book.last=System.currentTimeMillis();saveCatalog();}
 @Override protected void onResume(){super.onResume();if(readerBarsReady)applyReaderBars(controls);foregroundReading=true;refreshPageInfoObservers();if(ready){queueSave();active=SystemClock.elapsedRealtime();handler.postDelayed(tick,30000);}}
 @Override protected void onPause(){if(progressPill!=null)progressPill.cancelScrub();foregroundReading=false;stopPageInfoObservers();queuedTurns.clear();handler.removeCallbacks(drainTurn);record();save();active=0;handler.removeCallbacks(tick);super.onPause();}
 @Override protected void onDestroy(){restoreReaderBars();destroyed=true;stopPageInfoObservers();if(progressPill!=null)progressPill.cancelScrub();if(noteDialog!=null)noteDialog.dismiss();if(directoryPanel!=null)directoryPanel.dialog.dismiss();cancelSettle();queuedTurns.clear();handler.removeCallbacksAndMessages(null);htmlWorker.shutdownNow();synchronized(warmHtml){warmHtml.clear();htmlBytes=0;}if(web!=null){web.stopLoading();web.destroy();web=null;}if(image!=null)image.setImageDrawable(null);if(pdfNeighbor!=null)pdfNeighbor.setImageDrawable(null);pdfCache.clear();pdfCacheBytes=0;shownBitmap=null;pdfPreviewBitmap=null;if(pdfWorker!=null){try{pdfWorker.execute(()->{try{if(pdf!=null)pdf.close();else if(fd!=null)fd.close();}catch(Exception ignored){}});}catch(RejectedExecutionException ignored){}pdfWorker.shutdown();}else try{if(pdf!=null)pdf.close();else if(fd!=null)fd.close();}catch(Exception ignored){}super.onDestroy();}
}
