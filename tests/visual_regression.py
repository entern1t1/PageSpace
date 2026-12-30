from pathlib import Path
import hashlib
root=Path(__file__).resolve().parents[1]
old=root.parent/'0.12.3'
n=0
for f in (root/'app/src').rglob('*'):
    if f.is_file() and f.name not in {'MainActivity.java','Store.java','Dav.java','Book.java','OfflineCache.java'}:
        assert hashlib.sha256(f.read_bytes()).digest()==hashlib.sha256((old/f.relative_to(root)).read_bytes()).digest(), f
        n+=1
a,b=[(d/'app/src/main/java/com/xz1/reader/MainActivity.java').read_text(encoding='utf-8') for d in (old,root)]
end=' void importSheet(){'
assert a[:a.index(end)]==b[:b.index(end)]
start,end=' void sync(boolean interactive)',' void editCloudCategory(Book b,boolean uploadNow)'
assert a[a.index(start):a.index(end)]==b[b.index(start):b.index(end)]
print(f'{n+2} unchanged source/behavior checks passed.')