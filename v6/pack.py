import sys,hashlib
from zipfile import ZipFile, ZipInfo
from pathlib import Path
kind,src,root,out=sys.argv[1:]
src,root,out=map(Path,[src,root,out])
def sha(path):
 return hashlib.sha256(path.read_bytes()).hexdigest()
pins={'ae':'13e122f9dcae1bea2e1e8eb2977bb56e25710546e597ec4bad6f6840e894e0d4',
 'gt':'4ab7ce174a8f6fb7a90d8d11d56056aab2de577c36c6084b37ce890d7b1d67bf',
 'fc':'53dd0592d750a60d97d6c2c4d48b2b863b293c66ffb114a8b6fc7c7e37141d14'}
if not __debug__ or sha(src)!=pins[kind] or 'mods' in out.resolve().parts: raise SystemExit('Unexpected input, flags or destination')
changes={p.relative_to(root).as_posix():p.read_bytes() for p in root.rglob('*.class')}
expect={'ae':{'appeng/me/storage/Focus.class','appeng/me/storage/NetworkInventoryHandler.class','appeng/me/cache/NetworkMonitor.class'}}
expect["gt"]={"gregtech/common/tileentities/machines/MTEHatchInputBusME.class","gregtech/api/metatileentity/CoverableTileEntity.class","gregtech/api/metatileentity/implementations/MTEMultiBlockBase.class"}
expect["fc"]={"com/glodblock/github/util/DualityFluidInterface.class"}
assert set(changes)==expect[kind]
with ZipFile(src) as a:
 names=a.namelist()
 assert len(set(names))==len(names) and not any(n.upper().endswith(('.SF','.RSA','.DSA','.EC'))for n in names)
 with ZipFile(out,'x')as b:
  for n in a.infolist():
   b.writestr(n,changes[n.filename] if n.filename in changes else a.read(n))
  for k in sorted(set(changes)-set(names)):
   # Keep the original v6 release timestamp for reproducible builds.
   b.writestr(ZipInfo(k,(2026,12,29,14,39,56)),changes[k])
with ZipFile(src) as a, ZipFile(out) as b:
 assert not b.testzip()
 assert set(b.namelist())==set(names)|set(changes)
 assert {k for k in b.namelist() if k not in a.NameToInfo or b.read(k)!=a.read(k)}==set(changes)
print(sha(out),out)
