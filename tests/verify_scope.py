from pathlib import Path
import zipfile,sys,re
root=Path(__file__).resolve().parents[1]
before=Path(sys.argv[1]) if len(sys.argv)>1 else root.parent/"页间-0.12.10-source.zip"
changed={'app/build.gradle','app/src/main/java/com/xz1/reader/ReaderActivity.java','app/src/main/java/com/xz1/reader/EpubContents.java'}
with zipfile.ZipFile(before) as z:
    actual=set()
    for n in z.namelist():
        if not n.endswith('/') and z.read(n)!=(root/n).read_bytes():actual.add(n)
    assert changed==actual,(actual,changed)
    print(f"{len(z.namelist())-len(changed)} original files byte-identical.")
    path='app/src/main/java/com/xz1/reader/ReaderActivity.java'
    old=z.read(path).decode().replace('\r\n','\n');new=(root/path).read_text()
    # Compare important persistence / rendering methods that must not change.
    pairs=[(' void turn(int delta)',' String style()'),(' String style()',' static String mime('),(' WebResourceResponse local(',' byte[] chapterBytes('),
           (' void commitScreen(',' void slideChapterIn('),(' void setScreen(',' void scheduleDrain('),(' void jumpFragment(',' void markMenu('),
           (' void markMenu(',' @Override public void onActionModeStarted('),(' @Override public void onActionModeStarted(',' void record('),
           (' void record(',' @Override protected void onDestroy()'),(' Bitmap renderPdf(',' void show('),(' int pdfWidth()',' void loadToc()')]
    for a,b in pairs:
        old_end=b if b in old else ' void chapterMenu(){'
        assert old[old.index(a):old.index(old_end)]==new[new.index(a):new.index(b)],a
    assert 'chapterHeader.setVisibility(visible?View.INVISIBLE:View.VISIBLE)' in new
    assert 'content.addView(chapterHeader' in new and 'content.addView(web,new LinearLayout.LayoutParams(-1,0,1))' in new
    assert 'class DirectoryPanel' in new and 'BottomSheetDialog' in new and 'list.setSelection' in new
    print(f"{len(pairs)} unchanged reader behavior blocks and 3 UI structure checks passed.")
