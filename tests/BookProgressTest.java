package com.xz1.reader;
public final class BookProgressTest {
 static int n;static void c(boolean b,String s){if(!b)throw new AssertionError(s);n++;}
 static boolean near(double a,double b){return Math.abs(a-b)<1e-8;}
 public static void main(String[]args){
  c(near(BookProgress.fraction(1,4,1,4,false,1),.375),"logical book ratio, not only chapter");
  c(near(BookProgress.fraction(0,4,0,4,false,1),.0625),"first visible screen counted");
  c(near(BookProgress.fraction(3,4,4,5,false,1),1),"last book page complete");
  c(near(BookProgress.fraction(4,10,0,1,true,1),.5),"true PDF page ratio");
  c(near(BookProgress.fraction(4,10,0,1,true,2),.6),"PDF spread counts visible pair");
  c(near(BookProgress.fraction(9,10,0,1,true,2),1),"last PDF spread clamp");
  c(near(BookProgress.fraction(0,0,0,0,false,1),0),"zero count");
  c(BookProgress.percent(.5022,false).contains("约 50.22%"),"EPUB approximation visible");
  c(BookProgress.percent(.5022,true).equals("50.22%"),"PDF exact display");
  c(BookProgress.percent(.999999,false).equals("约 99.99%"),"no premature 100");
  c(BookProgress.percent(1,false).equals("约 100.00%"),"true end display");
  BookProgress.Target start=BookProgress.epubAt(0,4),middle=BookProgress.epubAt(.5,4),end=BookProgress.epubAt(1,4);
  c(start.chapter==0&&near(start.within,0),"seek book start");
  c(middle.chapter==1&&near(middle.within,1),"boundary is read-through end previous spine");
  c(end.chapter==3&&near(end.within,1),"seek end");
  c(BookProgress.screenAt(0,7)==0&&BookProgress.screenAt(1,7)==6,"screen bounds");
  c(BookProgress.screenAt(.5,8)==3,"fractional chapter seek");
  c(BookProgress.pdfAt(.5,10,1)==4&&BookProgress.pdfAt(.6,10,2)==4,"PDF inverse singles/spreads");
  c(BookProgress.pdfAt(0,10,1)==0&&BookProgress.pdfAt(1,10,2)==8,"PDF endpoints");
  for(int chapters:new int[]{1,2,4,11})for(int chapter=0;chapter<chapters;chapter++)for(int screens:new int[]{1,2,5,37})for(int screen:new int[]{0,screens/2,screens-1}){
   double ratio=BookProgress.fraction(chapter,chapters,screen,screens,false,1);
   BookProgress.Target t=BookProgress.epubAt(ratio,chapters);c(t.chapter==chapter&&BookProgress.screenAt(t.within,screens)==screen,"EPUB inverse current location");
   c((int)Math.floor(ratio*100+0.00001)==ReaderMath.percent(chapter,chapters,screen,screens,false,1),"existing bookshelf progress");
  }
  c(BookProgress.horizontalScrub(35,3,8),"intentional horizontal drag");
  c(!BookProgress.horizontalScrub(3,1,8),"small tap not drag");
  c(!BookProgress.horizontalScrub(10,30,8),"vertical movement not drag");
  c(!BookProgress.horizontalScrub(20,19,8),"diagonal movement not drag");
  c(near(BookProgress.dragFraction(90,100,200),0)&&near(BookProgress.dragFraction(210,100,200),1),"drag clamps");
  c(near(BookProgress.dragFraction(150,100,200),.5),"drag accessible interval");
  c(near(BookProgress.clamp(Double.NaN),0),"nonfinite safe");
  System.out.println(n+" book progress and gesture cases passed");
 }
}
