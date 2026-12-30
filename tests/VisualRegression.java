package com.xz1.reader;
import java.io.IOException;
import java.util.Calendar;
import java.util.TimeZone;
final class VisualRegression {
 static int checks=0;
 static void ok(boolean b){if(!b)throw new AssertionError();checks++;}
 public static void main(String[] args)throws Exception {
  ok(BookFiles.basename("0123456789abcdef0123456789abcdef","epub").equals("0123456789abcdef0123456789abcdef.epub"));
  try {BookFiles.basename("../other","epub");throw new AssertionError();} catch(IOException e){checks++;}
  try {BookFiles.basename("0123456789abcdef0123456789abcdef","zip");throw new AssertionError();} catch(IOException e){checks++;}
  ok(CoverRank.score("img/front.jpg","<img src=\"front.jpg\">")==80);
  ok(CoverRank.score("img/backcover.jpg","")==-100);
  TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
  Calendar c=Calendar.getInstance();c.clear();c.set(2026,11,30,23,55,30);long t=c.getTimeInMillis();
  ok(ReadingIntervals.nextDay(t)-t==270000);
  ok(ReadingIntervals.nextHour(t)-t==270000);
  c.set(2026,11,30,23,0,0);ok(ReadingIntervals.nextHour(c.getTimeInMillis())-c.getTimeInMillis()==3600000);
  System.out.println(checks+" offline helper checks passed.");
 }
}