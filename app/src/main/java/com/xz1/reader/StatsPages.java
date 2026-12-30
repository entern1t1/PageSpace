package com.xz1.reader;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONArray;

/** Separate calendar reports and foreground-reading journal; no simulated audio or annotation data. */
final class StatsPages {
 static final int EXPORT=35;
 final MainActivity a;
 int page=0,memoryMode=1,memoryOffset=0,diaryMode=0,dayOffset=0,range=1;
 Bitmap pendingPoster;
 static final int AMBER=0xffd8b274,VIOLET=0xffaba8d6,GREEN=0xff89c3ab,RED=0xffca91a5;
 StatsPages(MainActivity a){this.a=a;}
 String title(){return page==1?"阅读记忆":page==2?"阅读日志":"统计";}
 void open(int value){page=value;if(a.tab==2)a.refreshTab();else a.switchTab(2);}
 void menu(View anchor){
  if(!anchor.isAttachedToWindow()||a.nav==null)return;
  final int width=Math.max(dp(184),a.nav.getWidth()),height=dp(164);
  LinearLayout panel=a.vertical();panel.setBackground(a.shape(a.cardColor,28));panel.setClipToOutline(true);panel.setPadding(dp(6),dp(6),dp(6),dp(6));
  PopupWindow popup=new PopupWindow(panel,width,height,true);popup.setBackgroundDrawable(a.shape(a.cardColor,28));popup.setElevation(dp(8));popup.setOutsideTouchable(true);popup.setClippingEnabled(true);popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
  String[] labels={"统计总览","阅读记忆","阅读日志"};int[] icons={R.drawable.chart,R.drawable.stats_memory,R.drawable.stats_diary};
  for(int i=0;i<labels.length;i++){final int index=i;boolean selected=page==i;LinearLayout item=row();item.setPadding(dp(16),0,dp(12),0);item.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(a.dark?0x18ffffff:0x181d2635),a.shape(selected?a.selectedBlue:a.cardColor,22),a.shape(0xffffffff,22)));
   ImageView icon=new ImageView(a);icon.setImageResource(icons[i]);icon.setColorFilter(selected?0xffeaf1ff:a.muted);item.addView(icon,dp(24),dp(24));TextView label=label(labels[i],15,selected?0xffeaf1ff:a.ink);label.setPadding(dp(14),0,0,0);if(selected)label.setTypeface(null,1);item.addView(label,a.weight());item.setContentDescription(labels[i]);item.setSelected(selected);item.setOnClickListener(v->{popup.dismiss();open(index);});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.topMargin=i==0?0:dp(2);panel.addView(item,lp);
  }
  popup.showAsDropDown(a.nav,0,-a.nav.getHeight()-height-dp(8),Gravity.START);
 }
 int dp(float x){return a.dp(x);}
 TextView label(String s,int size,int col){return a.label(s,size,col);}
 LinearLayout row(){return a.row();}
 LinearLayout card(LinearLayout parent,String heading,int color){LinearLayout box=a.cardPanel();parent.addView(box,a.cardParams());if(!heading.isEmpty())box.addView(a.reportTitle(heading,color));return box;}
 void note(LinearLayout box,String text){TextView t=label(text,12,a.muted);t.setPadding(0,dp(9),0,dp(4));box.addView(t);}
 String day(Calendar c){return a.date(c);}
 Calendar copy(Calendar c){return (Calendar)c.clone();}
 Calendar add(Calendar c,int field,int value){Calendar t=copy(c);t.add(field,value);return t;}
 String format(Calendar c,String pattern){return new SimpleDateFormat(pattern,Locale.CHINA).format(c.getTime());}
 String time(long ms){return new SimpleDateFormat("HH:mm",Locale.CHINA).format(new Date(ms));}
 String datetime(long ms){return new SimpleDateFormat("M月d日 HH:mm",Locale.CHINA).format(new Date(ms));}
 int daysBetween(Calendar first,Calendar last){if(first.after(last))return 0;Calendar cursor=copy(first);int n=0;while(!cursor.after(last)&&n<370){n++;cursor.add(Calendar.DATE,1);}return n;}
 TreeMap<String,Long> totals(){TreeMap<String,Long> out=new TreeMap<>();for(Book b:a.store.books){Iterator<String> it=b.days.keys();while(it.hasNext()){String k=it.next();long sec=b.days.optLong(k);if(sec>0&&k.matches("\\d{4}-\\d{2}-\\d{2}"))out.put(k,out.getOrDefault(k,0L)+sec);}}return out;}
 long sum(Map<String,Long> values,Calendar from,Calendar to){long total=0;String f=day(from),t=day(to);for(Map.Entry<String,Long> entry:values.entrySet())if(entry.getKey().compareTo(f)>=0&&entry.getKey().compareTo(t)<=0)total+=entry.getValue();return total;}
 interface Pick{void pick(int index);}
 void tabs(LinearLayout v,String[] labels,int selected,Pick onPick){
  LinearLayout group=row();group.setPadding(dp(3),dp(3),dp(3),dp(3));group.setBackground(a.shape(a.surface,28));for(int i=0;i<labels.length;i++){final int index=i;TextView t=label(labels[i],labels.length>4?12:14,selected==i?a.ink:a.muted);t.setGravity(Gravity.CENTER);t.setSingleLine(true);if(selected==i){t.setTypeface(null,1);t.setBackground(a.shape(a.cardColor,25));}t.setOnClickListener(w->onPick.pick(index));group.addView(t,new LinearLayout.LayoutParams(0,dp(42),1));}LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);v.addView(group,p);
 }
 TextView circle(String text,Runnable action,boolean enabled){TextView t=label(text,25,enabled?a.ink:a.muted);t.setGravity(Gravity.CENTER);t.setBackground(a.shape(a.surface,30));t.setAlpha(enabled?1f:.45f);t.setEnabled(enabled);t.setOnClickListener(v->action.run());return t;}
 void dateSelect(LinearLayout v,String title,String subtitle,Runnable previous,Runnable next,boolean canNext){LinearLayout r=row();r.addView(circle("‹",previous,true),dp(42),dp(42));LinearLayout center=a.vertical();TextView t=label(title,18,a.ink);t.setTypeface(null,1);t.setGravity(Gravity.CENTER);center.addView(t);if(!subtitle.isEmpty()){TextView sub=label(subtitle,11,a.muted);sub.setGravity(Gravity.CENTER);center.addView(sub);}r.addView(center,a.weight());r.addView(circle("›",next,canNext),dp(42),dp(42));v.addView(r,a.cardParams());}
 void refresh(){a.refreshTab();}
 void render(){if(page==1)memory();else diary();}
 static final class Span{final Book b;final long start,end;Span(Book b,long s,long e){this.b=b;start=s;end=e;}}
 ArrayList<Span> spans(Calendar from,Calendar through){long start=from.getTimeInMillis(),end=add(through,Calendar.DATE,1).getTimeInMillis();ArrayList<Span> out=new ArrayList<>();for(Book book:a.store.books){for(int i=0;i<book.sessions.length();i++){JSONArray x=book.sessions.optJSONArray(i);if(x==null)continue;long s=x.optLong(0),e=x.optLong(1);if(s<=0||e<=s||e<=start||s>=end)continue;out.add(new Span(book,Math.max(start,s),Math.min(end,e)));if(out.size()>=30000)break;}if(out.size()>=30000)break;}out.sort(Comparator.comparingLong(x->x.start));return out;}
 void memory(){
  LinearLayout v=a.scrollBody();tabs(v,new String[]{"周","月","年"},memoryMode,i->{memoryMode=i;memoryOffset=0;refresh();});Calendar today=a.midnight(),start=copy(today);
  if(memoryMode==0){start.add(Calendar.DATE,-((start.get(Calendar.DAY_OF_WEEK)+5)%7));start.add(Calendar.DATE,memoryOffset*7);}
  else if(memoryMode==1){start.set(Calendar.DAY_OF_MONTH,1);start.add(Calendar.MONTH,memoryOffset);}
  else{start.set(Calendar.DAY_OF_YEAR,1);start.add(Calendar.YEAR,memoryOffset);}
  Calendar finish=add(start,memoryMode==0?Calendar.DATE:memoryMode==1?Calendar.MONTH:Calendar.YEAR,memoryMode==0?7:1);finish.add(Calendar.DATE,-1);Calendar end=finish.after(today)?today:finish;
  String caption=memoryMode==0?format(start,"M月d日")+" — "+format(finish,"M月d日"):format(start,memoryMode==1?"yyyy年M月":"yyyy年");
  dateSelect(v,caption,"截至 "+format(end,"M月d日"),()->{if(memoryOffset>-1000){memoryOffset--;refresh();}},()->{if(memoryOffset<0){memoryOffset++;refresh();}},memoryOffset<0);
  TreeMap<String,Long> values=totals();int count=daysBetween(start,end),active=0,workDays=0,weekendDays=0,goal=0,run=0,longest=0;long work=0,weekend=0,total=0,peak=0;String peakDay="";Calendar cursor=copy(start);
  for(int i=0;i<count;i++){String d=day(cursor);long n=values.getOrDefault(d,0L);total+=n;if(n>0)active++;if(n>=1800){run++;goal++;longest=Math.max(longest,run);}else run=0;if(n>peak){peak=n;peakDay=d;}int wd=cursor.get(Calendar.DAY_OF_WEEK);if(wd==Calendar.SATURDAY||wd==Calendar.SUNDAY){weekend+=n;weekendDays++;}else{work+=n;workDays++;}cursor.add(Calendar.DATE,1);}
  Map<Book,Long> bookTime=new HashMap<>();for(Book b:a.store.books){long s=0;Iterator<String> it=b.days.keys();while(it.hasNext()){String d=it.next();if(d.compareTo(day(start))>=0&&d.compareTo(day(end))<=0)s+=b.days.optLong(d);}if(s>0)bookTime.put(b,s);}
  long avg=total/Math.max(1,count);LinearLayout overview=card(v,"◴  本期概览",a.accent);overview.addView(label("总时长",13,a.muted));TextView big=label(a.duration(total),34,a.ink);big.setTypeface(null,1);big.setPadding(0,dp(5),0,dp(15));overview.addView(big);note(overview,format(start,"yyyy年M月d日")+" 至 "+format(end,"M月d日"));
  int bins=memoryMode==2?Math.max(1,end.get(Calendar.MONTH)+1):Math.max(1,daysBetween(start,end));long[] data=new long[bins];String[] labels=new String[bins];cursor=copy(start);
  for(int i=0;i<bins;i++){labels[i]=format(cursor,memoryMode==2?"M月":"d日");if(memoryMode==2){Calendar mEnd=add(cursor,Calendar.MONTH,1);mEnd.add(Calendar.DATE,-1);if(mEnd.after(end))mEnd=end;data[i]=sum(values,cursor,mEnd);cursor.add(Calendar.MONTH,1);}else{data[i]=values.getOrDefault(day(cursor),0L);cursor.add(Calendar.DATE,1);}}
  TextView detail=label("日均 "+a.duration(avg)+" · 点击日期查看详情",12,a.muted);overview.addView(a.new TrendGraph(data,labels,detail),-1,dp(185));overview.addView(detail);
  a.statPair(v,a.miniStat("▥","读过本数",bookTime.size()+" 本",AMBER),a.miniStat("✓","活跃天数",active+" 天",GREEN));a.statPair(v,a.miniStat("◴","日均时长",a.duration(avg),0xff96b4ff),a.miniStat("ϟ","最长连续",longest+" 天",RED));
  LinearLayout habits=card(v,"◉  阅读习惯",VIOLET);LinearLayout rr=row();rr.addView(new Ring(total>0),dp(96),dp(96));LinearLayout numbers=a.vertical();numbers.setPadding(dp(18),0,0,0);numbers.addView(label("阅读",13,a.muted));TextView reading=label(a.duration(total),19,a.ink);reading.setTypeface(null,1);numbers.addView(reading);note(numbers,"仅统计阅读界面使用时间");rr.addView(numbers,a.weight());habits.addView(rr);long wa=work/Math.max(1,workDays),we=weekend/Math.max(1,weekendDays),high=Math.max(1,Math.max(wa,we));habitBar(habits,"工作日日均",wa,high,0xff80b9c7);habitBar(habits,"周末日均",we,high,VIOLET);
  LinearLayout ranking=card(v,"▥  最常阅读的书籍",VIOLET);ArrayList<Book> ranked=new ArrayList<>(bookTime.keySet());ranked.sort((x,y)->Long.compare(bookTime.get(y),bookTime.get(x)));if(ranked.isEmpty())note(ranking,"这段时间没有阅读记录。");int rank=0;for(Book b:ranked.subList(0,Math.min(10,ranked.size()))){long sec=bookTime.get(b);LinearLayout r=row();r.setPadding(0,dp(9),0,dp(9));TextView num=label(""+(++rank),15,a.accent);num.setGravity(Gravity.CENTER);r.addView(num,dp(24),dp(62));Jacket cover=new Jacket(a);r.addView(cover,dp(41),-2);LinearLayout meta=a.vertical();meta.setPadding(dp(10),0,0,0);TextView title=label(b.title,14,a.ink);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);meta.addView(title);a.bar(meta,(float)sec/Math.max(1,total),a.accent);meta.addView(label(a.duration(sec)+" · "+Math.round(100f*sec/Math.max(1,total))+"%",12,a.muted));r.addView(meta,a.weight());a.bindBook(r,cover,b);ranking.addView(r);}
  LinearLayout highlights=card(v,"ϟ  阅读亮点",AMBER);a.insight(highlights,"∿","最长连续","每天累计 30 分钟",longest+" 天",VIOLET);a.insight(highlights,"☀","最高阅读日",peakDay.isEmpty()?"暂无":peakDay,a.duration(peak),AMBER);a.insight(highlights,"✓","达标天数","每天阅读满 30 分钟",goal+" 天",GREEN);
  heatCard(v,"▦  阅读分布",values,start,end);
  exportButton(v,"生成报告");
 }
 void habitBar(LinearLayout v,String name,long value,long maximum,int color){LinearLayout r=row();r.addView(label(name,13,a.muted),a.weight());r.addView(label(a.duration(value),14,a.ink));v.addView(r);a.bar(v,(float)value/Math.max(1,maximum),color);}
 final class Ring extends View{
  final boolean has;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);Ring(boolean v){super(a);has=v;}
  @Override protected void onDraw(Canvas c){float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.max(0,Math.min(cx,cy)-dp(8));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(10));paint.setColor(has?a.accent:a.surface);c.drawCircle(cx,cy,r,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(a.ink);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(20));paint.setTypeface(Typeface.DEFAULT_BOLD);c.drawText(has?"100%":"0%",cx,cy+dp(7),paint);}
 }
 void diary(){
  LinearLayout v=a.scrollBody();tabs(v,new String[]{"时间轴","曲线","意识流","待读","热力图"},diaryMode,i->{diaryMode=i;refresh();});
  Calendar today=a.midnight();TreeMap<String,Long> values=totals();
  if(diaryMode==0){Calendar chosen=add(today,Calendar.DATE,dayOffset);dateSelect(v,format(chosen,"M月d日 EEEE"),"",()->{if(dayOffset>-3650){dayOffset--;refresh();}},()->{if(dayOffset<0){dayOffset++;refresh();}},dayOffset<0);
   ArrayList<Span> history=spans(chosen,chosen);LinearLayout timeline=card(v,"",a.accent);long n=values.getOrDefault(day(chosen),0L);note(timeline,"当天阅读 "+a.duration(n));if(history.isEmpty()&&n>0)note(timeline,"旧版记录只有日总时长，未保存精确时段。");timeline.addView(new DayTimeline(chosen,history,dayOffset==0),-1,dp(24*48+24));
  }else if(diaryMode==1){rangeSelector(v);int n=rangeDays();Calendar from=add(today,Calendar.DATE,1-n);LinearLayout curve=card(v,"▥  曲线",0xff96b4ff);long total=sum(values,from,today);LinearLayout chips=row();chips.addView(badge("共 "+a.duration(total)),new LinearLayout.LayoutParams(0,dp(40),1));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(40),1);cp.leftMargin=dp(8);chips.addView(badge("日均 "+a.duration(total/n)),cp);curve.addView(chips);long[] seconds=new long[n];String[] labels=new String[n];Calendar cursor=copy(from);for(int i=0;i<n;i++){seconds[i]=values.getOrDefault(day(cursor),0L);labels[i]=format(cursor,"M/d");cursor.add(Calendar.DATE,1);}TextView detail=label("● 阅读   ·   点击日期查看详情",12,a.muted);curve.addView(new LineChart(seconds,labels,detail),-1,dp(220));curve.addView(detail);
   ArrayList<Span> history=spans(from,today);long[] hours=hourly(history);LinearLayout hour=card(v,"◴  一天中的阅读时段",AMBER);String[] labs=new String[24];for(int i=0;i<24;i++)labs[i]=String.format(Locale.ROOT,"%02d:00",i);TextView detail2=label(history.isEmpty()?"尚无详细时段，新版本开始记录。":"点击查看各时段累计时长",12,a.muted);hour.addView(new HoursChart(hours,labs,detail2),-1,dp(160));hour.addView(detail2);
  }else if(diaryMode==2){rangeSelector(v);Calendar from=add(today,Calendar.DATE,1-rangeDays());ArrayList<Span> records=spans(from,today);LinearLayout feed=card(v,"阅读轨迹",VIOLET);note(feed,"按真实阅读片段展示，不推测阅读想法。");if(records.isEmpty())note(feed,"暂无精确的阅读片段，新版读书后会出现在这里。");Collections.reverse(records);for(Span event:records.subList(0,Math.min(100,records.size()))){LinearLayout r=row();r.setPadding(0,dp(8),0,dp(8));TextView mark=a.statIcon("▥",a.selectedBlue);r.addView(mark,dp(32),dp(32));LinearLayout meta=a.vertical();meta.setPadding(dp(10),0,dp(5),0);TextView book=label(event.b.title,14,a.ink);book.setMaxLines(2);book.setEllipsize(TextUtils.TruncateAt.END);meta.addView(book);meta.addView(label(datetime(event.start)+" — "+time(event.end),11,a.muted));r.addView(meta,a.weight());r.addView(label(a.duration((event.end-event.start)/1000),12,a.accent));r.setOnClickListener(w->{if(!a.busy)a.open(event.b);});feed.addView(r);}
  }else if(diaryMode==3){LinearLayout unread=card(v,"▥  待读书籍",a.accent);int count=0;for(Book b:a.store.books)if(b.seconds==0){count++;LinearLayout r=row();r.setPadding(0,dp(8),0,dp(8));Jacket jacket=new Jacket(a);r.addView(jacket,dp(45),-2);LinearLayout text=a.vertical();text.setPadding(dp(12),0,0,0);TextView name=label(b.title,15,a.ink);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);text.addView(name);text.addView(label(b.author.isEmpty()?"尚未开始阅读":b.author,12,a.muted));r.addView(text,a.weight());a.bindBook(r,jacket,b);unread.addView(r);}if(count==0)note(unread,"没有待读书籍。");else note(unread,"共 "+count+" 本尚未累计阅读时长的书。");
  }else{rangeSelector(v);Calendar from=add(today,Calendar.DATE,1-rangeDays());heatCard(v,"▦  阅读热力图",values,from,today);}
  exportButton(v,"生成海报");
 }
 int rangeDays(){return new int[]{7,30,90,365}[range];}
 void rangeSelector(LinearLayout v){tabs(v,new String[]{"7 天","30 天","90 天","一年"},range,i->{range=i;refresh();});}
 TextView badge(String s){TextView t=label(s,13,a.ink);t.setTypeface(null,1);t.setGravity(Gravity.CENTER);t.setBackground(a.shape(a.surface,24));return t;}
 long[] hourly(ArrayList<Span> values){long[] h=new long[24];for(Span event:values){long start=event.start;while(start<event.end){long next=Math.min(event.end,ReadingIntervals.nextHour(start));if(next<=start)next=event.end;h[ReadingIntervals.cal(start).get(Calendar.HOUR_OF_DAY)]+=next-start;start=next;}}for(int i=0;i<24;i++)h[i]/=1000;return h;}
 final class DayTimeline extends View {
  final Calendar day;final ArrayList<Span> history;final boolean today;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);DayTimeline(Calendar d,ArrayList<Span> h,boolean t){super(a);day=d;history=h;today=t;setContentDescription("当天阅读时间轴");}
  @Override protected void onDraw(Canvas c){float left=dp(43),right=getWidth()-dp(2),top=dp(11),step=dp(48);p.setTextSize(dp(11));p.setTypeface(Typeface.DEFAULT);p.setStrokeWidth(dp(1));
   for(int i=0;i<24;i++){float y=top+i*step;p.setColor(a.surface);c.drawLine(left,y,right,y,p);p.setTextAlign(Paint.Align.LEFT);p.setColor(a.muted);c.drawText(String.format(Locale.ROOT,"%02d:00",i),0,y+dp(4),p);}
   long start=day.getTimeInMillis(),end=add(day,Calendar.DATE,1).getTimeInMillis();double secondsPerDay=Math.max(1,end-start);
   for(Span span:history){float y=top+24*step*(float)((span.start-start)/secondsPerDay),bottom=top+24*step*(float)((span.end-start)/secondsPerDay);bottom=Math.max(y+dp(4),bottom);p.setColor(a.selectedBlue);c.drawRoundRect(left+dp(2),y,right,bottom,dp(6),dp(6),p);if(bottom-y>dp(17)){p.setColor(0xffecf1ff);p.setTextSize(dp(11));c.save();c.clipRect(left+dp(4),y,right,bottom);c.drawText(span.b.title,left+dp(7),y+dp(13),p);c.restore();}}
   if(today){long now=System.currentTimeMillis();float y=top+24*step*(float)((now-start)/secondsPerDay);p.setColor(0xffca91a5);p.setStrokeWidth(dp(2));c.drawLine(left,y,right,y,p);c.drawCircle(left,y,dp(4),p);}
   if(history.isEmpty()){p.setColor(a.muted);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(13));c.drawText("当天没有详细阅读记录",left+(right-left)/2,top+step*6,p);}
  }
 }
 final class LineChart extends View {
  final long[] values;final String[] labels;final TextView detail;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);int selected=-1;long peak=1;
  LineChart(long[] d,String[] l,TextView t){super(a);values=d;labels=l;detail=t;for(long x:d)peak=Math.max(peak,x);setContentDescription("阅读曲线，点击日期查看时长");}
  @Override protected void onDraw(Canvas c){float left=dp(5),right=getWidth()-dp(5),top=dp(16),bottom=getHeight()-dp(29),w=(right-left)/Math.max(1,values.length-1);p.setStrokeWidth(dp(1));p.setColor(a.surface);for(int i=0;i<=4;i++){float y=top+(bottom-top)*i/4f;c.drawLine(left,y,right,y,p);}
   Path path=new Path();for(int i=0;i<values.length;i++){float x=left+i*w,y=bottom-(bottom-top)*values[i]/Math.max(1f,peak);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(dp(2.5f));p.setColor(0xff96b4ff);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
   p.setTextSize(dp(10));p.setTextAlign(Paint.Align.CENTER);for(int i=0;i<values.length;i++)if(i==0||i==values.length-1||i==Math.round((values.length-1)*.25f)||i==Math.round((values.length-1)*.5f)||i==Math.round((values.length-1)*.75f)){p.setColor(a.muted);float x=left+i*w;x=Math.max(dp(15),Math.min(getWidth()-dp(15),x));c.drawText(labels[i],x,bottom+dp(18),p);}
   if(selected>=0){float x=left+selected*w,y=bottom-(bottom-top)*values[selected]/Math.max(1f,peak);p.setColor(a.accent);c.drawCircle(x,y,dp(4),p);}
  }
  @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)return true;if(e.getAction()==MotionEvent.ACTION_UP){float left=dp(5),right=getWidth()-dp(5);selected=Math.max(0,Math.min(values.length-1,Math.round((e.getX()-left)/Math.max(1,right-left)*(values.length-1))));detail.setText(labels[selected]+" · "+a.duration(values[selected]));invalidate();performClick();return true;}return true;}
  @Override public boolean performClick(){super.performClick();return true;}
 }
 final class HoursChart extends View{
  final long[] values;final String[] labels;final TextView detail;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);int selected=-1;long peak=1;
  HoursChart(long[] d,String[] l,TextView t){super(a);values=d;labels=l;detail=t;for(long x:d)peak=Math.max(peak,x);setContentDescription("一天中的阅读时段图");}
  @Override protected void onDraw(Canvas c){float l=dp(5),r=getWidth()-dp(5),t=dp(6),b=getHeight()-dp(24),cell=(r-l)/24f;p.setColor(a.surface);c.drawLine(l,b,r,b,p);for(int i=0;i<24;i++){float h=(b-t)*values[i]/Math.max(1f,peak);float x=l+i*cell;p.setColor(i==selected?a.accent:AMBER);if(h>0)c.drawRoundRect(x+dp(1),b-h,x+cell-dp(1),b,dp(3),dp(3),p);}p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(11));p.setColor(a.muted);for(int i=0;i<=24;i+=6)c.drawText(""+i,Math.max(dp(9),Math.min(getWidth()-dp(9),l+i*cell)),b+dp(17),p);}
  @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)return true;if(e.getAction()==MotionEvent.ACTION_UP){selected=Math.max(0,Math.min(23,(int)((e.getX()-dp(5))/Math.max(1,getWidth()-dp(10))*24)));detail.setText(labels[selected]+" · "+a.duration(values[selected]));invalidate();performClick();return true;}return true;}
  @Override public boolean performClick(){super.performClick();return true;}
 }
 void heatCard(LinearLayout v,String title,Map<String,Long> days,Calendar from,Calendar to){LinearLayout box=card(v,title,GREEN);TextView details=label("点击日期查看阅读时长",12,a.muted);HeatGrid heat=new HeatGrid(days,from,to,details);box.addView(heat,-1,dp(Math.max(100,heat.rows*27+28)));box.addView(details);}
 final class HeatGrid extends View{
  final ArrayList<String> dates=new ArrayList<>();final ArrayList<Long> vals=new ArrayList<>();final ArrayList<Integer> nums=new ArrayList<>();final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final int first,rows;final TextView detail;long max=1;
  HeatGrid(Map<String,Long> values,Calendar from,Calendar to,TextView t){super(a);detail=t;first=(from.get(Calendar.DAY_OF_WEEK)+5)%7;Calendar cur=copy(from);while(!cur.after(to)&&dates.size()<370){long n=values.getOrDefault(day(cur),0L);dates.add(day(cur));vals.add(n);nums.add(cur.get(Calendar.DAY_OF_MONTH));max=Math.max(max,n);cur.add(Calendar.DATE,1);}rows=Math.max(1,(first+dates.size()+6)/7);setContentDescription("按日期显示阅读热力图");}
  @Override protected void onDraw(Canvas c){float w=getWidth()/7f,h=dp(27),top=dp(23);p.setTypeface(Typeface.DEFAULT);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(11));p.setColor(a.muted);String[] week={"一","二","三","四","五","六","日"};for(int k=0;k<7;k++)c.drawText(week[k],w*(k+.5f),dp(13),p);
   for(int i=0;i<dates.size();i++){int ix=first+i,x=ix%7,y=ix/7;long val=vals.get(i);float f=(float)Math.sqrt((double)val/max);int color=val==0?a.surface:blend(a.surface,a.accent,.35f+.65f*f);p.setColor(color);float left=x*w+dp(3),upper=top+y*h+dp(2);c.drawRoundRect(left,upper,(x+1)*w-dp(3),upper+h-dp(4),dp(6),dp(6),p);p.setColor(val>0&&f>.4?0xff17273c:a.ink);c.drawText(""+nums.get(i),w*(x+.5f),upper+h*.59f,p);}
  }
  @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)return true;if(e.getAction()==MotionEvent.ACTION_UP){int x=(int)(e.getX()/Math.max(1,getWidth()/7f)),y=(int)((e.getY()-dp(23))/dp(27));int i=y*7+x-first;if(e.getY()>=dp(23)&&i>=0&&i<dates.size())detail.setText(dates.get(i)+" · "+a.duration(vals.get(i)));performClick();return true;}return true;}
  @Override public boolean performClick(){super.performClick();return true;}
 }
 int blend(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 void exportButton(LinearLayout v,String name){TextView button=label("▧  "+name,17,0xfff4f7ff);button.setTypeface(null,1);button.setGravity(Gravity.CENTER);button.setBackground(a.touchShape(a.selectedBlue,28));button.setOnClickListener(w->capture(v,button));LinearLayout.LayoutParams p=a.cardParams();p.height=dp(54);v.addView(button,p);}
 void capture(LinearLayout content,View export){int w=content.getWidth(),h=Math.max(1,export.getTop());if(w<=0||h<=0){a.message("页面尚未完成加载");return;}try{float scale=Math.min(1f,Math.min(1080f/w,4600f/h));Bitmap bmp=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round((h+dp(50))*scale)),Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bmp);c.drawColor(a.paper);c.scale(scale,scale);Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);text.setTypeface(Typeface.DEFAULT_BOLD);text.setColor(a.ink);text.setTextSize(dp(24));c.drawText("页间 · "+title(),dp(10),dp(33),text);c.translate(0,dp(50));c.clipRect(0,0,w,h);content.draw(c);if(pendingPoster!=null)pendingPoster.recycle();pendingPoster=bmp;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/png");i.putExtra(Intent.EXTRA_TITLE,"页间-"+title()+"-"+a.date(a.midnight())+".png");a.startActivityForResult(i,EXPORT);}catch(OutOfMemoryError|RuntimeException e){a.message("生成报告图片失败，请稍后重试");}}
 void exportResult(int result,Intent data){Bitmap bmp=pendingPoster;pendingPoster=null;if(bmp==null)return;if(result!=Activity.RESULT_OK||data==null||data.getData()==null){bmp.recycle();return;}Uri target=data.getData();a.executor.execute(()->{String error=null;try(OutputStream out=a.getContentResolver().openOutputStream(target,"w")){if(out==null||!bmp.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("图片保存失败");}catch(Exception e){error=e.getMessage();}finally{bmp.recycle();}final String err=error;a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;if(err!=null)a.message(err);else Toast.makeText(a,"报告图片已保存",Toast.LENGTH_SHORT).show();});});}
}
