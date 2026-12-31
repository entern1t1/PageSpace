from pathlib import Path
root=Path(__file__).resolve().parents[1];s=(root/'app/src/main/java/com/xz1/reader/ReaderActivity.java').read_text(encoding='utf-8')
top=s[s.index(' top=new LinearLayout(this);'):s.index(' // Two compact rows')]
bottom=s[s.index(' // Two compact rows'):s.index(' configureReaderBars();')]
guards={
 'top only back and book title': 'back=chrome("‹",this::finish)' in top and 'text(book.title,15)' in top and not any(x in top for x in ('chapterMenu','markMenu','layoutDialog')),
 'bottom directories and reading tools': all(x in bottom for x in ('this::chapterMenu','this::markMenu','this::layoutDialog','this::jump')),
 'bottom arrows keep previous/next page': '()->turn(-1),"上一页"' in bottom and '()->turn(1),"下一页"' in bottom,
 'native two-row footer': 'bottom.addView(progressPill' in bottom and 'bottom.addView(statusRow,statusParams)' in bottom,
 'EPUB approximate and chapter-local pages': 'BookProgress.percent(ratio,epub==null)' in s and 'committedInfoPages="本章 "+(screen+1)+"/"+screens' in s,
 'PDF real page count': 'String pos=(page+1)' in s and '"/"+count()+" 页"' in s,
 'no seek on small tap or vertical gesture': 'BookProgress.horizontalScrub(e.getX()-startX,e.getY()-startY,slop)' in s,
 'scrub state once on release': 'boolean commit=canScrub();cancelScrub();if(commit)seekBook(value)' in s,
 'cancel resets fill and no seek': 'case MotionEvent.ACTION_CANCEL:cancelScrub();' in s,
 'reflow-aware inverse chapter seek': 'pendingBookWithin=target.within' in s and 'BookProgress.screenAt(pendingBookWithin,total)' in s,
 'no chapter duplicate in top control bar': 'chromeTitle.setText(book.title);counterTitle.setText(title)' in s,
 'four default corner values': 'INFO_DEFAULT={INFO_CHAPTER,INFO_BATTERY,INFO_PROGRESS,INFO_PAGES}' in s,
 'four options separately persisted': 'ed.putInt(INFO_KEYS[i],pageInfo[i])' in s and 'prefs.getInt(INFO_KEYS[i],INFO_DEFAULT[i])' in s,
 'corner information bands never overlay body': 'immersiveTop=infoBand(0);content.addView(immersiveTop' in s and 'immersiveBottom=infoBand(2);content.addView(immersiveBottom' in s,
 'visibility keeps fixed band heights': 'immersiveTop.setVisibility(controls?View.INVISIBLE:View.VISIBLE)' in s and 'immersiveBottom.setVisibility(controls?View.INVISIBLE:View.VISIBLE)' in s,
 'real battery passive broadcast': 'Intent.ACTION_BATTERY_CHANGED' in s and 'BatteryManager.EXTRA_LEVEL' in s and 'unregisterReceiver(pageBattery)' in s,
 'time update scheduled only when visible': 'infoIsVisible()&&infoUses(INFO_TIME)' in s and 'handler.removeCallbacks(pageClock)' in s,
 'page info setting accessible from Aa': 'button("阅读页信息（四角）",this::pageInfoDialog)' in s,
 'committed reading info only': 'committedInfoTitle=title' in s and 'committedInfoProgress=percent' in s and 'committedInfoPages=pos' in s,
 'hidden tool control remains': 'top.setVisibility(visible?View.VISIBLE:View.GONE);bottom.setVisibility(visible?View.VISIBLE:View.GONE)' in s,
 'transparent status and fixed paper': 'w.setStatusBarColor(Color.TRANSPARENT)' in s and 'root.setBackgroundColor(paperColor)' in s and 'matchEpubPaper(token)' in s and 'immersiveTop.setBackgroundColor(color)' in s,
 'status only hide API30 and legacy': 'controller.hide(WindowInsets.Type.statusBars())' in s and 'View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY' in s,
 'stable safe inset despite status visibility': 'getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout())' in s and 'getStableInsetTop()' in s and 'if(safe!=stableStatusTop)' in s,
 'status restored on explicit finish': '@Override public void finish(){restoreReaderBars();super.finish();}' in s,
 'actual reading location committed by original method': 'book.readerPage=screen;book.readerPages=screens;book.chapter=page;book.scroll=0;updateCounter()' in s,
}
assert all(guards.values()),[k for k,v in guards.items() if not v]
print(len(guards),'reader progress UI and status bar source guards passed')
