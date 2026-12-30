package com.xz1.reader;
import java.util.Arrays;
final class ReaderUpgradeTest{
 static int checks=0;
 static void ok(boolean b,String msg){if(!b)throw new AssertionError(msg);checks++;}
 public static void main(String[] args){
  ok(ReaderMath.percent(0,0,0,0,false,1)==0,"unknown progress");
  ok(ReaderMath.percent(0,10,0,10,false,1)==1,"first page");
  ok(ReaderMath.percent(9,10,9,10,false,1)==100,"last page");
  ok(ReaderMath.percent(2,10,0,1,true,2)==40,"pdf spread progress");
  ok(ReaderMath.percent(9,10,0,1,true,2)==100,"odd last page");
  ok(ReaderMath.percent(-3,1,-1,0,false,1)==0,"clamp low");
  ok(ReaderMath.zone(.01f,18)==0&&ReaderMath.zone(.99f,18)==2,"edge taps");
  ok(ReaderMath.zone(.50f,33)==1,"center tap");
  ok(ReaderMath.zone(.25f,18)==1&&ReaderMath.zone(.25f,33)==0,"custom width");
  ok(ReaderMath.spreadPage(0,7,1,true)==2,"spread next");
  ok(ReaderMath.spreadPage(2,7,-1,true)==0,"spread back");
  ok(ReaderMath.spreadPage(0,7,-1,true)==0,"first page clamp");
  ok(ReaderMath.spreadPage(6,7,1,true)==6,"last page clamp");
  int[] px=new int[100*140];Arrays.fill(px,0xffffffff);
  ok(Arrays.equals(ReaderMath.crop(px,100,140),new int[]{0,0,100,140}),"blank page preserved");
  for(int y=20;y<120;y++)for(int x=18;x<82;x++)px[y*100+x]=0xff141414;
  int[] cut=ReaderMath.crop(px,100,140);
  ok(cut[0]>0&&cut[1]>0&&cut[2]<100&&cut[3]<140,"crop white margins");
  ok(cut[0]<18&&cut[1]<20&&cut[2]>81&&cut[3]>119,"keep content with padding");
  Arrays.fill(px,0xffffffff);for(int i=0;i<140;i++)px[i*100]=0xff000000;
  cut=ReaderMath.crop(px,100,140);ok(cut[0]==0,"ink at edge preserved");
  Arrays.fill(px,0xffddd7c0);ok(Arrays.equals(ReaderMath.crop(px,100,140),new int[]{0,0,100,140}),"colored page not blindly cropped");
  Arrays.fill(px,0xffffffff);px[50]=0xff000000;ok(Arrays.equals(ReaderMath.crop(px,100,140),new int[]{0,0,100,140}),"isolated noise does not crop blank page");
  ok(Arrays.equals(ReaderMath.crop(new int[0],0,0),new int[]{0,0,0,0}),"empty sample");
  System.out.println(checks+" reader math/crop checks passed.");
 }
}
