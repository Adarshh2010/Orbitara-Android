"""Deterministic layout of authentic Android captures; no synthesized interface."""
from PIL import Image, ImageDraw, ImageFont, ImageCms
from pathlib import Path
import json, hashlib

ROOT=Path(__file__).resolve().parent.parent
REPO=ROOT.parents[3]
CAPTURES=ROOT.parent/'launch_2026-10-08/captures'
FONTS=REPO/'app/src/main/res/font'
LOCKED=Path('/Users/adarshupadhyay/Downloads/Orbitara-Play-Store-Final')
S=2
W,H=1080,1920
CREAM='#F2EDE2'; INK='#171615'; GOLD='#8A6A2D'; DARK='#111114'; IVORY='#F5EFE6'; DGOLD='#C8A96E'
PROFILE=ImageCms.ImageCmsProfile(ImageCms.createProfile('sRGB')).tobytes()

SPECS=[
 dict(n=1,theme='light',category='PERSONAL ASTROLOGY',lines=['Your astrology','super app.'],italic=1,size=108,align='left',sub='Astrology, made personal.',sub_y=348,sub_align='left',hero=True,panels=[dict(source='02_home_light_collapsed.png',crop=[0,320,1080,1565],width=936,y=585)]),
 dict(n=2,theme='light',category='YOUR DAILY READING',lines=['A little clarity.','Every day.'],italic=1,size=106,align='left',gold=True,panels=[dict(source='18_daily_dark.png',crop=[0,270,1080,1010],width=984,y=475),dict(source='18_daily_dark.png',crop=[0,1310,1080,1625],width=984,y=1300)]),
 dict(n=3,theme='dark',category='ASK ORBITARA',lines=['Still on','your mind?'],italic=1,size=108,align='left',sub='5 welcome questions included.',sub_y=348,sub_align='left',panels=[dict(source='ask_reconnect_supplied.jpg',crop=[0,330,1080,1790],width=936,y=475)]),
 dict(n=4,theme='dark',category='YOUR BIRTH CHART',lines=['Meet your','birth chart.'],italic=1,size=104,align='center',panels=[dict(source='06_chart_placements_light.png',crop=[0,300,1080,1925],width=936,y=410)]),
 dict(n=5,theme='light',category='COMPATIBILITY',lines=['See how','you connect.'],italic=None,size=106,align='center',panels=[dict(source='08_compatibility_light.png',crop=[0,450,1080,2030],width=936,y=430)]),
 dict(n=6,theme='dark',category='DAILY TAROT',lines=['One card.','A fresh perspective.'],italic=1,size=98,align='center',gold=True,sub='Daily tarot, with the meaning behind each card.',sub_y=348,sub_align='center',panels=[dict(source='13_tarot_dark.png',crop=[174,350,906,1614],width=710,y=500)]),
 dict(n=7,theme='light',category='THE LIVE SKY',lines=['See the sky','as it changes.'],italic=None,size=104,align='left',sub='Planetary positions from NASA JPL orbital elements.',sub_y=1750,sub_align='center',panels=[dict(source='19_explore_light.png',crop=[0,470,1080,1670],width=980,y=535)]),
 dict(n=8,theme='dark',category='ORBITARA WELLNESS',lines=['Make room','to breathe.'],italic=1,size=106,align='left',panels=[dict(source='15_sound_active_dark.png',crop=[0,240,1080,635],width=900,y=400),dict(source='15_sound_active_dark.png',crop=[0,980,1080,1985],width=900,y=840)]),
]

def font(kind,size,weight=500):
 if kind=='serif':p=FONTS/'cormorantgaramond_regular.ttf'
 elif kind=='italic':p=ROOT.parent/'launch_2026-10-08/working/CormorantGaramond-Italic.ttf'
 elif kind=='brand':p=FONTS/'cinzel_regular.ttf'
 else:p=FONTS/'dmsans_regular.ttf'
 f=ImageFont.truetype(str(p),round(size*S))
 if kind=='sans':f.set_variation_by_axes([32,weight])
 else:f.set_variation_by_axes([weight])
 return f

def txt(d,xy,text,kind,size,color,weight=500,align='left',tracking=0):
 f=font(kind,size,weight)
 x,y=xy
 if tracking:
  widths=[d.textlength(c,font=f)/S for c in text]
  tw=sum(widths)+tracking*(len(text)-1)
  if align=='right':x-=tw
  if align=='center':x-=tw/2
  for c,cw in zip(text,widths):
   d.text((round(x*S),round(y*S)),c,font=f,fill=color,anchor='lt')
   x+=cw+tracking
  return
 a={'left':'lt','center':'mt','right':'rt'}[align]
 d.text((round(x*S),round(y*S)),text,font=f,fill=color,anchor=a)

def panel(canvas,path,crop,width,y,theme,radius=22,border=False):
 raw=Image.open(path).convert('RGB');im=raw.crop(crop)
 height=round(im.height*width/im.width)
 assert y+height<=1870,(path.name,y+height)
 x=(W-width)//2
 im=im.resize((width*S,height*S),Image.Resampling.LANCZOS)
 mask=Image.new('L',im.size,0);md=ImageDraw.Draw(mask)
 md.rounded_rectangle((0,0,im.width-1,im.height-1),radius=radius*S,fill=255)
 canvas.paste(im,(x*S,y*S),mask)
 d=ImageDraw.Draw(canvas)
 if border:d.rounded_rectangle((x*S,y*S,(x+width)*S-1,(y+height)*S-1),radius=radius*S,outline='#CEC6B6' if theme=='light' else '#353338',width=2)
 return dict(x=x,y=y,width=width,height=height)

def source_path(name):
 p=ROOT/'captures'/name
 return p if p.exists() else CAPTURES/name

def hero_constellation(d):
 # Existing Pisces geometry from ConstellationMapVisual.kt; background ornament only.
 pts=[(.48,.85),(.66,.76),(.80,.60),(.90,.55),(.94,.66),(.84,.72),(.36,.55),(.24,.22)]
 pts=[(-400+x*1800,200+y*1800) for x,y in pts]
 for a,b in [(0,1),(1,2),(2,3),(3,4),(4,5),(5,2),(0,6),(6,7)]:
  d.line(tuple(round(v*S) for p in [pts[a],pts[b]] for v in p),fill='#DDD4C4',width=2)
 for x,y in pts:
  d.ellipse(((x-3)*S,(y-3)*S,(x+3)*S,(y+3)*S),fill='#C9BCA3')

def render(spec):
 dark=spec['theme']=='dark'; bg=DARK if dark else CREAM; fg=IVORY if dark else INK
 gold=DGOLD if dark else GOLD
 img=Image.new('RGB',(W*S,H*S),bg);d=ImageDraw.Draw(img)
 if spec.get('hero'):hero_constellation(d)
 # The approved logo is used as provided, proportionally reduced, never redrawn or recoloured.
 logo=Image.open(LOCKED/'Orbitara-Logo.png').convert('RGB').resize((44*S,44*S),Image.Resampling.LANCZOS)
 img.paste(logo,(68*S,52*S))
 txt(d,(127,64),'ORBITARA','brand',25,fg,400,tracking=3.8)
 txt(d,(1008,67),spec['category'],'sans',20,gold,550,align='right',tracking=1.8)
 for k,line in enumerate(spec['lines']):
  kind='italic' if spec.get('italic')==k else 'serif'
  color=gold if spec.get('gold') and k==1 else fg
  txt(d,(540 if spec['align']=='center' else 72,129+k*99),line,kind,spec['size'],color,500,align=spec['align'])
 if spec.get('sub'):
  align=spec.get('sub_align','left')
  txt(d,(540 if align=='center' else 72,spec.get('sub_y',342)),spec['sub'],'sans',28,'#BCB7AD' if dark else '#615B50',400,align=align)
 rects=[]
 for p in spec['panels']:
  rect=panel(img,source_path(p['source']),p['crop'],p['width'],p['y'],spec['theme'])
  rects.append(dict(**p,placement=rect,raw_sha256=hashlib.sha256(source_path(p['source']).read_bytes()).hexdigest()))
 img=img.resize((W,H),Image.Resampling.LANCZOS)
 path=ROOT/'final'/f"{spec['n']:02d}_final.png"
 img.save(path,format='PNG',icc_profile=PROFILE,optimize=True)
 return dict(**spec,rendered_panels=rects,final_sha256=hashlib.sha256(path.read_bytes()).hexdigest())

def contact(size=270):
 margin=24;gap=20;cols=4;ch=round(size*16/9)
 out=Image.new('RGB',(margin*2+size*cols+gap*(cols-1),margin*2+ch*2+gap),'#D8D1C4')
 for n in range(1,9):
  im=Image.open(ROOT/'final'/f'{n:02d}_final.png');im=im.resize((size,ch),Image.Resampling.LANCZOS)
  out.paste(im,(margin+((n-1)%4)*(size+gap),margin+((n-1)//4)*(ch+gap)))
 out.save(ROOT/('contact_sheet.png' if size==270 else f'working/contact_{size}.png'),icc_profile=PROFILE)

if __name__=='__main__':
 out=[render(s) for s in SPECS]
 (ROOT/'working/composition_manifest.json').write_text(json.dumps(out,indent=2))
 contact();contact(180);contact(360)
 print('Rendered exactly eight RGB PNGs and three review scales.')
