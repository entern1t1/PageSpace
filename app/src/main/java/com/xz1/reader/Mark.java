package com.xz1.reader;
import org.json.*;import java.util.*;
final class Mark {
 String id,type,quote,note;int chapter,screen,start,end;float fraction;long created;
 Mark(String type,int chapter,int screen,float fraction,int start,int end,String quote,String note){this.id=UUID.randomUUID().toString();this.type=type;this.chapter=chapter;this.screen=screen;this.fraction=fraction;this.start=start;this.end=end;this.quote=quote;this.note=note;created=System.currentTimeMillis();}
 JSONObject json(){JSONObject j=new JSONObject();try{j.put("id",id).put("type",type).put("chapter",chapter).put("screen",screen).put("fraction",fraction).put("start",start).put("end",end).put("quote",quote).put("note",note).put("created",created);}catch(Exception ignored){}return j;}
 static Mark parse(JSONObject j){Mark m=new Mark(j.optString("type","bookmark"),Math.max(0,j.optInt("chapter")),Math.max(0,j.optInt("screen")),Math.max(0f,Math.min(1f,(float)j.optDouble("fraction",0))),j.optInt("start",-1),j.optInt("end",-1),j.optString("quote"),j.optString("note"));m.id=j.optString("id",m.id);m.created=j.optLong("created",0);return m;}
 static ArrayList<Mark> all(Book b){ArrayList<Mark> out=new ArrayList<>();for(int i=0;i<b.marks.length();i++){JSONObject j=b.marks.optJSONObject(i);if(j!=null)out.add(parse(j));}return out;}
 static void remove(Book b,String id){JSONArray a=new JSONArray();for(Mark m:all(b))if(!m.id.equals(id))a.put(m.json());b.marks=a;}
 static void update(Book b,Mark mark){JSONArray a=new JSONArray();boolean found=false;for(Mark m:all(b)){if(m.id.equals(mark.id)){a.put(mark.json());found=true;}else a.put(m.json());}if(!found)a.put(mark.json());b.marks=a;}
 String title(){return type.equals("bookmark")?"书签":type.equals("note")?"笔记":"划线";}
 String summary(){String s=!quote.isEmpty()?quote:!note.isEmpty()?note:"当前位置";s=s.replaceAll("\\s+"," ").trim();return title()+" · "+s.substring(0,Math.min(56,s.length()));}
}
