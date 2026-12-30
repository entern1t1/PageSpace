from pathlib import Path
import hashlib,re
root=Path(__file__).resolve().parents[1]
old=root.parent/'0.12.4'
java=root/'app/src/main/java/com/xz1/reader'
n=0
for f in (root/'app/src').rglob('*'):
    if f.is_file() and f.name not in {'MainActivity.java','ReaderActivity.java','Store.java','Dav.java','Book.java','ReaderMath.java','Mark.java','ProgressSync.java'}:
        assert hashlib.sha256(f.read_bytes()).digest()==hashlib.sha256((old/f.relative_to(root)).read_bytes()).digest(), f
        n+=1
reader=(java/'ReaderActivity.java').read_text(encoding='utf-8')
assert "script-src 'none'" in reader and 'addJavascriptInterface' not in reader
assert 's.setAllowFileAccess(false)' in reader and 's.setAllowContentAccess(false)' in reader
assert 's.setJavaScriptCanOpenWindowsAutomatically(false)' in reader
assert 'if(!"https".equals(u.getScheme())||!"reader.local".equals(u.getHost())' in reader
assert 'full.slice(r.start,r.end)===r.quote' in reader
assert 'mode.getMenu()' in reader and 'captureSelection(false,mode)' in reader
sync=(java/'ProgressSync.java').read_text(encoding='utf-8')
assert 'progress-"+id+".json"' in sync and 'DIR=".pagespace-progress"' in sync
assert '.put("quote"' not in sync and '.put("note"' not in sync and '.put("title"' not in sync and '.put("seconds"' not in sync
assert 't<=timestamp(b)' in sync and 'Store.read(r.body().byteStream(),LIMIT)' in sync
assert 'd.safe(url)' in sync and 'Dav.parts(d.root)' in sync
assert 'progressSync",false' in sync
main=(java/'MainActivity.java').read_text(encoding='utf-8')
assert 'ProgressSync.enabled(this)' in main and 'matchesShelf(b)' in main and 'changeCollection(b)' in main
assert 'String[] kinds={"全部摘录","划线","笔记","书签"}' in main
print(f'{n} unchanged files and 12 static security/feature checks passed.')
