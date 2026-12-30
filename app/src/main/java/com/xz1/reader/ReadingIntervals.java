package com.xz1.reader;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.*;
/** Day totals stay compatible; new foreground reading spans are stored with wall-clock bounds. */
final class ReadingIntervals {
 static Calendar cal(long ms){Calendar c=Calendar.getInstance();c.setTimeInMillis(ms);return c;}
 static long nextDay(long ms){Calendar c=cal(ms);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);c.add(Calendar.DATE,1);return c.getTimeInMillis();}
 static long nextHour(long ms){Calendar c=cal(ms);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);c.add(Calendar.HOUR_OF_DAY,1);return c.getTimeInMillis();}
 static void record(Book book,long from,long to,long seconds){
  if(seconds<=0||to<=from)return;book.seconds+=seconds;
  SimpleDateFormat fmt=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);long cursor=from,left=seconds;
  try{while(cursor<to&&left>0){long boundary=nextDay(cursor);if(boundary<=cursor)boundary=to;long end=Math.min(to,boundary);long duration=end==to?left:Math.min(left,(end-cursor)/1000);String day=fmt.format(new Date(cursor));if(duration>0)book.days.put(day,book.days.optLong(day)+duration);left-=duration;cursor=end;}}
  catch(JSONException ignored){}
  try{JSONArray spans=book.sessions;JSONArray recent=spans.length()==0?null:spans.optJSONArray(spans.length()-1);long priorEnd=recent==null?0:recent.optLong(1);
   if(recent!=null&&priorEnd>=from-1500L&&priorEnd<=from+1500L&&recent.optLong(0)<to){recent.put(1,Math.max(priorEnd,to));}
   else spans.put(new JSONArray().put(from).put(to));
   // Keep detailed records compact; daily totals are never pruned.
   if(spans.length()>4096){JSONArray compact=new JSONArray();for(int i=spans.length()-4096;i<spans.length();i++){JSONArray span=spans.optJSONArray(i);if(span!=null)compact.put(span);}book.sessions=compact;}
  }catch(JSONException ignored){}
 }
}
