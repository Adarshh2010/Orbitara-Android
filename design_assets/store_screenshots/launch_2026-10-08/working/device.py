import sys, subprocess, json, datetime, hashlib
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parent.parent
SERIAL='5DTKC6LBPFWC85K7'
if sys.argv[1]=='capture':
 name=sys.argv[2]
 path=ROOT/'captures'/(name+'.png')
 data=subprocess.check_output(['adb','-s',SERIAL,'exec-out','screencap','-p'])
 path.write_bytes(data)
 im=Image.open(path);im.resize((540,1200)).save(ROOT/'working/current.png')
 record={'file':path.name,'captured_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sha256':hashlib.sha256(data).hexdigest(),'device':SERIAL,'size':im.size}
 with (ROOT/'captures/capture_log.jsonl').open('a') as f:f.write(json.dumps(record)+'\n')
 print(path)
elif sys.argv[1]=='ui':
 raw=subprocess.check_output(['android','layout','--device='+SERIAL]).decode()
 (ROOT/'working/current_layout.json').write_text(raw)
 for x in json.loads(raw):
  if 'text' in x or 'content-desc' in x or 'state' in x:
   print({k:v for k,v in x.items() if k in ['text','content-desc','center','state']})
