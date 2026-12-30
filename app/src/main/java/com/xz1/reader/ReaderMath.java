package com.xz1.reader;
/** Pure pagination and crop math, shared by UI and regression checks. */
final class ReaderMath {
 static int clamp(int x,int lo,int hi){return Math.max(lo,Math.min(x,hi));}
 static int percent(int chapter,int chapters,int screen,int screens,boolean pdf,int spread){
  if(chapters<=0||chapter<0)return 0;double units=pdf?Math.min(chapters,chapter+Math.max(1,spread)):Math.max(0,chapter)+((double)clamp(screen+1,0,Math.max(1,screens))/Math.max(1,screens));return clamp((int)Math.floor(units*100.0/chapters+0.00001),0,100);
 }
 static int zone(float f,int width){float edge=clamp(width,10,33)/100f;return f<edge?0:f>1-edge?2:1;}
 static int spreadPage(int page,int count,int direction,boolean spread){if(count<=0)return 0;return clamp(page+direction*(spread?2:1),0,count-1);}
 static boolean nonWhite(int v){int r=(v>>16)&255,g=(v>>8)&255,b=v&255;return Math.min(r,Math.min(g,b))<236;}
 static int[] crop(int[] pixels,int w,int h){
  if(w<4||h<4||pixels.length!=w*h)return new int[]{0,0,w,h};
  int[] rows=new int[h],cols=new int[w];int ink=0;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++)if(nonWhite(pixels[y*w+x])){rows[y]++;cols[x]++;ink++;}
  if(ink<Math.max(3,w*h/500))return new int[]{0,0,w,h};
  int l=0,t=0,r=w,b=h;int rowThreshold=Math.max(1,w/250),colThreshold=Math.max(1,h/250);
  while(t<h/4&&rows[t]<=rowThreshold)t++;while(b>h-h/4&&rows[b-1]<=rowThreshold)b--;
  while(l<w/4&&cols[l]<=colThreshold)l++;while(r>w-w/4&&cols[r-1]<=colThreshold)r--;
  int padX=Math.max(1,w/80),padY=Math.max(1,h/80);l=Math.max(0,l-padX);r=Math.min(w,r+padX);t=Math.max(0,t-padY);b=Math.min(h,b+padY);
  if(r-l<w/2||b-t<h/2)return new int[]{0,0,w,h};return new int[]{l,t,r,b};
 }
}
