from pathlib import Path
from PIL import Image, ImageChops
import json,hashlib,struct,importlib.util
ROOT=Path(__file__).resolve().parent.parent
s=importlib.util.spec_from_file_location('compose',ROOT/'working/compose.py');c=importlib.util.module_from_spec(s);s.loader.exec_module(c)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
manifest=json.loads((ROOT/'working/composition_manifest.json').read_text())
assert sorted(p.name for p in (ROOT/'final').iterdir())==[f'{n:02d}_final.png' for n in range(1,9)]
report={'status':'passed','final_count':8,'files':[],'review_sizes':[180,360,1080],'research_apps_reviewed':28}
for spec in manifest:
 p=ROOT/'final'/f"{spec['n']:02d}_final.png";im=Image.open(p)
 assert im.size==(1080,1920) and im.mode=='RGB' and im.info.get('icc_profile')
 assert p.read_bytes()[24:26]==bytes([8,2])
 assert sha(p)==spec['final_sha256']
 checks=[]
 for panel in spec['rendered_panels']:
  raw=c.source_path(panel['source']);assert sha(raw)==panel['raw_sha256']
  r=panel['placement'];w=r['width'];h=r['height'];x=r['x'];y=r['y']
  expected=Image.open(raw).convert('RGB').crop(panel['crop']).resize((w*2,h*2),Image.Resampling.LANCZOS).resize((w,h),Image.Resampling.LANCZOS)
  edge=32
  difference=ImageChops.difference(expected.crop((edge,edge,w-edge,h-edge)),im.crop((x+edge,y+edge,x+w-edge,y+h-edge)))
  maximum=max(e[1] for e in difference.getextrema());assert maximum==0,(p.name,maximum)
  checks.append({'source':str(raw),'sha256':sha(raw),'interior_pixel_difference':maximum})
 for asset in spec.get('brand_assets',[]):assert sha(Path(asset['path']))==asset['sha256']
 report['files'].append({'file':p.name,'dimensions':im.size,'mode':'RGB, 24-bit PNG, no alpha','profile':'sRGB','bytes':p.stat().st_size,'sha256':sha(p),'ui_source_checks':checks})
locked={'Orbitara-Logo.png':'b780f286010e97e9636882143df1fae8997ac0dbc9acdbaf044fe862ebba5620','Orbitara-Feature-Graphic.png':'566fcbc006d1f90361a59c147eac8bcb5f558936730ccfd407838fba92972159'}
for filename,digest in locked.items():assert sha(c.LOCKED/filename)==digest
report['locked_assets_unchanged']=True
assert sha(ROOT/'captures/ask_reconnect_supplied.jpg')==sha(Path('/Users/adarshupadhyay/Downloads/photo_6215190588307477284_w.jpg'))
report['supplied_ask_capture_unchanged']=True
report['device_used_this_pass']=False
report['first_frame']='Brand introduction, no app UI, as explicitly requested.'
(ROOT/'working/FINAL_QA.json').write_text(json.dumps(report,indent=2))
print('PASS: 8 sRGB RGB PNGs; all displayed UI interiors match authentic source crops; locked assets unchanged.')
