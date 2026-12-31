from pathlib import Path
from zipfile import ZipFile
import sys, hashlib
src,overlay,dest=map(Path,sys.argv[1:])
if not __debug__ or hashlib.sha256(src.read_bytes()).hexdigest()!='f424492fd54f1a8a4e804bf20c5160169952fd7c27788c8632c3cbb2fbcf49ea' or 'mods' in dest.resolve().parts:
    raise SystemExit('Unexpected input or destination')
changes={f.relative_to(overlay).as_posix():f.read_bytes() for f in overlay.rglob('*.class')}
prefix='com/glodblock/github/'
assert set(changes)=={prefix+'network/SPacketMEUpdateBuffer.class'} | {
    prefix+'client/gui/container/'+name+'.class' for name in
    ['base/FCContainerMonitor','ContainerItemMonitor','ContainerFluidPatternTerminal','ContainerFluidPatternTerminalEx']
}
with ZipFile(src) as a, ZipFile(dest,'x') as b:
    for entry in a.infolist():
        k=entry.filename
        b.writestr(entry,changes[k] if k in changes else a.read(entry))
with ZipFile(src) as a, ZipFile(dest) as b:
    assert a.namelist()==b.namelist() and not b.testzip()
    assert {k for k in a.namelist() if a.read(k)!=b.read(k)}==set(changes)
