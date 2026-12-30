package com.xz1.reader;
import java.util.*;
final class CoverRank {
 static int score(String path,String hint){
  String n=path.substring(path.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
  int s=n.matches(".*(backcover|back-cover|logo|icon|封底).*")?-100:n.matches(".*(cover|front|封面).*")?50:0;
  int i=hint.indexOf(n);
  for(int j=0;i>=0&&j<10;j++,i=hint.indexOf(n,i+n.length())){
   int start=hint.lastIndexOf('<',i),end=hint.indexOf('>',i);
   if(start>=0&&end>start&&end-start<2000){
    String tag=hint.substring(start,end);
    if(tag.contains("cover-image")||tag.contains("id=\"cover\"")||tag.contains("id='cover'"))return 120;
    if(tag.startsWith("<img ")||tag.startsWith("<image "))s=Math.max(s,80);
   }
  }return s;
 }
}
