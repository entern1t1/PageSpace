package com.xz1.reader;
/** Shared lightweight, unit-testable paging physics. Pixel inputs use actual screen density. */
final class TurnMotion {
 static final int QUEUE_LIMIT=6;
 static boolean horizontal(float dx,float dy,float slop){return Math.abs(dx)>slop&&Math.abs(dx)>Math.abs(dy)*1.10f;}
 static int direction(float dx,float dy,long ms,int width,float density){if(Math.abs(dx)<Math.abs(dy)*1.15f)return 0;float min=Math.max(19*density,width*.045f);float speed=Math.abs(dx)*1000f/Math.max(1,ms);float slow=Math.max(32*density,width*.12f);return Math.abs(dx)>=slow||Math.abs(dx)>=min&&speed>=420*density?(dx<0?1:-1):0;}
 static int targetX(int screen,int width,int maxScroll){return Math.min(Math.max(0,maxScroll),Math.max(0,screen*Math.max(1,width)));}
 static int dragX(int anchor,float dx,int width,int maxScroll){long desired=Math.round(anchor-dx);int lower=Math.max(0,anchor-width),upper=Math.min(Math.max(0,maxScroll),anchor+width);return (int)Math.max(lower,Math.min(upper,desired));}
 static long settleMs(int distance,int width){return distance==0?0:Math.max(65,Math.min(135,Math.round(75+60*Math.min(1f,Math.abs(distance)/(float)Math.max(1,width)))));}
 static int pdfTarget(int page,int count,int direction,boolean spread){if(count<1)return -1;int step=spread?2:1;if(direction>0&&page+step>=count||direction<0&&page<=0)return -1;return Math.max(0,Math.min(count-1,page+direction*step));}
 static int pageCount(int range,int width){return Math.max(1,(int)Math.ceil((double)Math.max(1,range)/Math.max(1,width)-.025));}
 static float edgeResistance(float dx,int width){return Math.max(-width*.16f,Math.min(width*.16f,dx*.20f));}
}
