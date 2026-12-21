"""Read only [AE2-284-IF] lines. Do not print unrelated log contents."""
import collections, sys, re
from pathlib import Path
if len(sys.argv)!=2:
    raise SystemExit('python3 summarize.py <log>')
slots=collections.Counter()
verify=collections.Counter()
check=collections.Counter()
hits=collections.Counter()
selector=re.compile(r"-?\d+(?:,-?\d+){3}(?:,dual|,(?:part|dual-part),(?:NORTH|SOUTH|WEST|EAST|UP|DOWN)|,dual-p2p,(?:NORTH|SOUTH|WEST|EAST|UP|DOWN),(?:in|out),-?\d+)?")
for line in Path(sys.argv[1]).open(encoding='latin-1'):
    if '[AE2-284-IF] ' not in line:continue
    data=dict(s.split('=',1) for s in line.split('[AE2-284-IF] ',1)[1].split() if '=' in s)
    key=data.get('at','')
    if not selector.fullmatch(key):continue
    action=data.get('action')
    if action=='check':
        slots[key,int(data['slot']),data['tagged']=='true',data['pattern']=='true',data['emitter']=='true']+=1
    elif action=='verify':
        verify[key]+=int(data['mismatch'])
        check[key]+=1
    elif action in ('pair','skip'):
        hits[key,action]+=1
if not slots and not verify and not hits:raise SystemExit('No interface events found. No conclusion.')
for k,n in slots.most_common():
    print('at=%s slot=%s tagged=%s pattern=%s emitter=%s attempts=%d'%(*k,n))
for key in sorted(check):
    print('at=%s models=%d mismatched_entries=%d'%(key,check[key],verify[key]))
for key,action in sorted(hits):print('at=%s observed=%s (first hit only)'%(key,action))
