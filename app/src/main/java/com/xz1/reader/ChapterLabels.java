package com.xz1.reader;
import java.util.*;
/** Pure UI location lookup. A fragment is current only after its measured page. */
final class ChapterLabels {
 static int current(List<EpubContents.Entry> entries,int chapter,int screen,Map<Integer,Integer> measured){
  if(entries==null)return -1;int selected=-1,best=-1,depth=-1;
  for(int i=0;i<entries.size();i++){EpubContents.Entry e=entries.get(i);if(e.chapter!=chapter)continue;
   Integer at=e.fragment.isEmpty()?Integer.valueOf(0):measured.get(i);
   if(at==null||at<0||at>screen)continue;
   if(at>best||at==best&&e.depth>=depth){selected=i;best=at;depth=e.depth;}
  }return selected;
 }
 static String title(EpubContents.Catalog catalog,int chapter,int screen,Map<Integer,Integer> measured){
  if(catalog==null)return "第 "+(chapter+1)+" 章";
  int idx=current(catalog.entries,chapter,screen,measured);
  return idx>=0?catalog.entries.get(idx).title:catalog.fallbackTitle(chapter);
 }
}
