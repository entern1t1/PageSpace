package com.xz1.reader;
import java.util.Locale;
/** Existing logical read-through progress, with an inverse for deliberate book seeking.
 * EPUB uses spine items and current pagination, not a fabricated whole-book page count.
 */
final class BookProgress{
 static double clamp(double f){return Double.isFinite(f)?Math.max(0,Math.min(1,f)):0;}
 static double fraction(int chapter,int count,int screen,int screens,boolean pdf,int span){
  if(count<=0||chapter<0)return 0;
  double units=pdf?Math.min(count,(long)chapter+Math.max(1,span)):Math.max(0,chapter)+(double)ReaderMath.clamp(screen+1,0,Math.max(1,screens))/Math.max(1,screens);
  return clamp(units/count);
 }
 static String percent(double ratio,boolean pdf){
  double percent=Math.floor(clamp(ratio)*10000.0+0.00000001)/100.0;
  return (pdf?"":"约 ")+String.format(Locale.ROOT,"%.2f%%",percent);
 }
 static final class Target{final int chapter;final double within;Target(int c,double w){chapter=c;within=w;}}
 static Target epubAt(double ratio,int count){
  if(count<=0)return new Target(0,0);
  double u=clamp(ratio)*count;
  int chapter=ReaderMath.clamp((int)Math.ceil(u-0.000000001)-1,0,count-1);
  return new Target(chapter,clamp(u-chapter));
 }
 static int screenAt(double within,int screens){
  int n=Math.max(1,screens);
  return ReaderMath.clamp((int)Math.ceil(clamp(within)*n-0.000000001)-1,0,n-1);
 }
 static int pdfAt(double ratio,int count,int span){
  if(count<=0)return 0;
  return ReaderMath.clamp((int)Math.ceil(clamp(ratio)*count-0.000000001)-Math.max(1,span),0,count-1);
 }
 static double dragFraction(float x,float left,float right){return right>left?clamp((x-left)/(right-left)):0;}
 static boolean horizontalScrub(float dx,float dy,int slop){return Math.abs(dx)>slop&&Math.abs(dx)>Math.abs(dy)*1.25f;}
}
