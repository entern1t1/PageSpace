package com.xz1.reader;
public final class TurnMotionTest {
 static int n; static void check(boolean ok){if(!ok)throw new AssertionError("check "+(n+1));n++;}
 public static void main(String[] args){
 check(TurnMotion.horizontal(40,5,15));check(!TurnMotion.horizontal(10,40,15));check(!TurnMotion.horizontal(6,1,15));
 check(TurnMotion.direction(-400,4,800,720,2)==1);check(TurnMotion.direction(400,4,800,720,2)==-1);check(TurnMotion.direction(-20,4,50,720,2)==0);check(TurnMotion.direction(-60,4,30,720,2)==1);check(TurnMotion.direction(-60,4,1000,720,2)==0);check(TurnMotion.direction(-400,500,100,720,2)==0);
 check(TurnMotion.dragX(720,-100,720,2200)==820);check(TurnMotion.dragX(720,-210,720,2200)==930);check(TurnMotion.dragX(720,900,720,2200)==0);check(TurnMotion.dragX(1440,-900,720,2000)==2000);check(TurnMotion.targetX(3,720,2000)==2000);check(TurnMotion.targetX(-1,720,2000)==0);
 check(TurnMotion.settleMs(0,720)==0);check(TurnMotion.settleMs(10,720)>=65);check(TurnMotion.settleMs(720,720)<=135);check(TurnMotion.pdfTarget(8,10,1,true)==-1);check(TurnMotion.pdfTarget(8,11,1,true)==10);check(TurnMotion.pdfTarget(10,11,-1,true)==8);check(TurnMotion.pdfTarget(0,11,-1,false)==-1);check(TurnMotion.pdfTarget(3,11,1,false)==4);check(TurnMotion.pageCount(2880,720)==4);check(TurnMotion.edgeResistance(-9999,720)>=-720*.16f);check(TurnMotion.QUEUE_LIMIT==6);
 System.out.println("TurnMotion: "+n+" checks passed");}
}
