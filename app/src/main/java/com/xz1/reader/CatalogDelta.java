package com.xz1.reader;

import org.json.*;
import java.util.*;

/** Three-way catalog merge, called under Store's short process-wide file transaction lock. */
final class CatalogDelta {
 static final Set<String> POSITION=new HashSet<>(Arrays.asList("chapter","scroll","readerPage","readerPages","locations","progressSpan","progressAt"));
 static LinkedHashMap<String,JSONObject> snapshot(List<Book> books)throws JSONException{
  LinkedHashMap<String,JSONObject> out=new LinkedHashMap<>();for(Book b:books)out.put(b.id,new JSONObject(b.json().toString()));return out;
 }
 static boolean same(Object a,Object b){return Objects.equals(a,b)||(a!=null&&b!=null&&a.toString().equals(b.toString()));}
 static JSONObject copy(JSONObject o)throws JSONException{return new JSONObject(o.toString());}
 static long timestamp(JSONObject o){return o.optLong("progressAt",0)>0?o.optLong("progressAt"):o.optLong("last",0);}
 static LinkedHashMap<String,JSONObject> merge(Map<String,JSONObject> base,Map<String,JSONObject> proposed,Map<String,JSONObject> disk)throws JSONException{
  LinkedHashMap<String,JSONObject> result=new LinkedHashMap<>();
  for(Map.Entry<String,JSONObject> entry:proposed.entrySet()){
   String id=entry.getKey();JSONObject local=entry.getValue(),old=base.get(id),latest=disk.get(id);
   if(old==null){result.put(id,copy(latest==null?local:latest));continue;} // concurrent discovery of same remote ID
   if(latest==null)continue; // another owner deliberately removed this book; never resurrect a stale reader
   JSONObject row=copy(latest);boolean moved=false,otherMoved=false;
   for(String k:POSITION){moved|=!same(old.opt(k),local.opt(k));otherMoved|=!same(old.opt(k),latest.opt(k));}
   if(moved&&(!otherMoved||timestamp(local)>timestamp(latest)))for(String k:POSITION)row.put(k,local.opt(k));
   Iterator<String> keys=local.keys();while(keys.hasNext()){String k=keys.next();if(POSITION.contains(k)||same(old.opt(k),local.opt(k)))continue;
    if(k.equals("last"))row.put(k,Math.max(local.optLong(k),latest.optLong(k)));
    else row.put(k,local.opt(k));
   }
   result.put(id,row);
  }
  // Deletions are intentional only for an ID present in this owner's baseline.
  for(Map.Entry<String,JSONObject> e:disk.entrySet())if(!base.containsKey(e.getKey())&&!result.containsKey(e.getKey()))result.put(e.getKey(),copy(e.getValue()));
  // Preserve disk order for existing rows; freshly imported rows are ahead of it in the owner order.
  LinkedHashMap<String,JSONObject> ordered=new LinkedHashMap<>();for(String id:proposed.keySet())if(!disk.containsKey(id)&&result.containsKey(id))ordered.put(id,result.get(id));for(String id:disk.keySet())if(result.containsKey(id))ordered.put(id,result.get(id));for(String id:result.keySet())if(!ordered.containsKey(id))ordered.put(id,result.get(id));return ordered;
 }
}
