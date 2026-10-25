"""Deterministic layout of authentic Android captures; no synthesized interface."""
from PIL import Image, ImageDraw, ImageFont, ImageCms, ImageChops, ImageFilter
from pathlib import Path
import json, hashlib, math

ROOT=Path(__file__).resolve().parent.parent
REPO=ROOT.parents[2]
CAPTURES=ROOT.parent/'launch_2026-10-08/captures'
FONTS=REPO/'app/src/main/res/font'
LOCKED=Path('/Users/adarshupadhyay/Downloads/Orbitara-Play-Store-Final')
S=2
W,H=1080,1920
CREAM='#F2EDE2'; INK='#171615'; GOLD='#8A6A2D'; DARK='#111114'; IVORY='#F5EFE6'; DGOLD='#C8A96E'
PROFILE=ImageCms.ImageCmsProfile(ImageCms.createProfile('sRGB')).tobytes()

SPECS=[
 dict(n=1,theme='light',category='PERSONAL ASTROLOGY',lines=['Your astrology','super app.'],italic=1,size=120,align='center',hero=True,panels=[]),
 dict(n=2,theme='light',category='YOUR DAILY READING',lines=['Know your day','before it starts.'],italic=1,size=106,align='left',gold=True,panels=[dict(source='day_focus_supplied.jpg',crop=[0,250,1080,2080],width=820,y=470)]),
 dict(n=3,theme='dark',category='ASK ORBITARA',lines=['Ask the question','you keep inside.'],italic=1,size=102,align='left',sub='Start with 5 free questions.',sub_y=348,sub_align='left',free_questions_badge=True,panels=[dict(source='ask_reconnect_supplied.jpg',crop=[0,330,1080,1790],width=936,y=475)]),
 dict(n=4,theme='dark',category='YOUR BIRTH CHART',lines=['Meet your','birth chart.'],italic=1,size=104,align='center',panels=[dict(source='06_chart_placements_light.png',crop=[0,300,1080,1925],width=936,y=410)]),
 dict(n=5,theme='light',category='COMPATIBILITY',lines=['See your','match.'],italic=None,size=106,align='center',sub='How well do you and your partner match?',sub_y=348,sub_align='center',panels=[dict(source='08_compatibility_light.png',crop=[0,450,1080,2030],width=936,y=430)]),
 dict(n=6,theme='dark',category='DAILY TAROT',lines=['Draw a card.','Find a new angle.'],italic=1,size=98,align='center',gold=True,sub='A daily tarot card. A moment to reflect.',sub_y=348,sub_align='center',panels=[dict(source='13_tarot_dark.png',crop=[174,350,906,1614],width=710,y=500)]),
 dict(n=7,theme='light',category='THE LIVE SKY',lines=['See the sky','as it changes.'],italic=None,size=104,align='left',sub='Planetary positions from NASA JPL orbital elements.',sub_y=348,sub_align='left',method_chips=True,panels=[dict(source='19_explore_light.png',crop=[0,470,1080,1670],width=980,y=535)]),
 dict(n=8,theme='dark',category='THE ORBITARA WORLD',lines=['There is more','to explore.'],italic=1,size=106,align='left',sub='Horoscope, meditation, wellness, journal, palmistry — and more.',sub_y=348,sub_align='left',feature_showcase=True,panels=[]),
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
  baseline=y*S-f.getbbox(text,anchor='ls')[1]
  for c,cw in zip(text,widths):
   d.text((round(x*S),round(baseline)),c,font=f,fill=color,anchor='ls')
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

def free_questions_badge(img,x=72,y=348,w=550,h=98):
 # A static pulse treatment keeps the offer obvious in a screenshot while staying legible
 # at Play Store thumbnail size. It is an emphasis device, not a new product promise.
 glow=Image.new('RGBA',img.size,(0,0,0,0));gd=ImageDraw.Draw(glow)
 gd.rounded_rectangle((x*S,y*S,(x+w)*S,(y+h)*S),radius=18*S,fill=(200,169,110,88))
 glow=glow.filter(ImageFilter.GaussianBlur(14*S));img=Image.alpha_composite(img.convert('RGBA'),glow).convert('RGB')
 d=ImageDraw.Draw(img)
 d.rounded_rectangle((x*S,y*S,(x+w)*S,(y+h)*S),radius=18*S,fill='#C8A96E',outline='#E4CC9A',width=2*S)
 # Three little rays suggest a pulse without pretending this static listing asset is animated.
 cx=(x+w-28)*S;cy=(y+h//2)*S
 d.arc((cx-17*S,cy-17*S,cx+17*S,cy+17*S),300,60,fill='#F8F0DF',width=2*S)
 d.line((cx+19*S,cy-12*S,cx+27*S,cy-20*S),fill='#F8F0DF',width=2*S)
 d.line((cx+23*S,cy+1*S,cx+33*S,cy+1*S),fill='#F8F0DF',width=2*S)
 txt(d,(x+24,y+14),'START WITH','sans',17,'#382B18',600,tracking=2)
 txt(d,(x+24,y+44),'5 FREE QUESTIONS','sans',36,'#171615',700,align='left')
 return img

def method_chips(img,y=405):
 d=ImageDraw.Draw(img)
 chips=[(72,280,'NASA JPL','ORBITAL ELEMENTS','#E9DFC9','#8A6A2D'),
        (372,460,'SWISS EPHEMERIS','COMPARISON REFERENCE','#E7E0D5','#766A57')]
 for x,w,label,detail,fill,outline in chips:
  h=84
  d.rounded_rectangle((x*S,y*S,(x+w)*S,(y+h)*S),radius=16*S,fill=fill,outline=outline,width=2*S)
  txt(d,(x+18,y+16),label,'sans',26,outline,650,tracking=0.7)
  txt(d,(x+18,y+53),detail,'sans',17,'#615B50',500,tracking=0.6)
 return img

def feature_showcase(img):
 # Editorial index built from the app's own engraved feature plates. It contains no
 # invented controls or data; labels match the live Explore feature names.
 res=REPO/'app/src/main/res/drawable-nodpi'
 plates=[('engraving_draco_ink.webp','Horoscope','Daily sky notes'),('engraving_hercules_ink.webp','Palmistry','Read your hand'),
         ('engraving_hounds_ink.webp','Compatibility','Understand your bond'),('engraving_lyra_ink.webp','Meditation','Make room to breathe'),
         ('engraving_pegasus_ink.webp','Wellness','Sound and stillness'),('engraving_unicorn_ink.webp','Journal','Write it down')]
 d=ImageDraw.Draw(img)
 logo=Image.open(LOCKED/'Orbitara-Logo.png').convert('RGB').resize((44*S,44*S),Image.Resampling.LANCZOS)
 img.paste(logo,(68*S,52*S))
 txt(d,(127,64),'ORBITARA','brand',25,IVORY,400,tracking=3.8)
 txt(d,(1008,67),'THE ORBITARA WORLD','sans',20,DGOLD,550,align='right',tracking=1.8)
 txt(d,(72,129),'There is more','serif',106,IVORY,500)
 txt(d,(72,228),'to explore.','italic',106,IVORY,500)
 txt(d,(72,348),'Horoscope, meditation, wellness, journal, palmistry — and more.','sans',28,'#BCB7AD',400)
 x0,y0=72,575; tilew,tileh,gap=436,405,34
 for i,(asset,label,detail) in enumerate(plates):
  x=x0+(i%2)*(tilew+gap);y=y0+(i//2)*(tileh+gap)
  d.rounded_rectangle((x*S,y*S,(x+tilew)*S,(y+tileh)*S),radius=20*S,fill='#18181E',outline='#3B3731',width=2*S)
  art=Image.open(res/asset).convert('RGBA').resize((tilew*S,round(tilew*1010/1200)*S),Image.Resampling.LANCZOS)
  # The source engravings are the same plates used by ExploreFeature in the app.
  art.putalpha(art.getchannel('A').point(lambda a:round(a*.24)))
  img.paste(art,(x*S,y*S+8*S),art)
  txt(d,(x+24,y+310),label,'serif',40,IVORY,500)
  txt(d,(x+24,y+355),detail,'sans',19,DGOLD,500,tracking=1.0)
 return img

def hero_background(img):
 # Use the same projected catalogue and engraving mask as EngravedSky.kt.
 res=REPO/'app/src/main/res'
 chart=json.loads((res/'raw/sky_charts.json').read_text())['pisces']
 grain=Image.open(res/'drawable-nodpi/paper_grain.webp').convert('RGB')
 tiled=Image.new('RGB',img.size)
 for y in range(0,img.height,grain.height):
  for x in range(0,img.width,grain.width):tiled.paste(grain,(x,y))
 paper=Image.blend(img,ImageChops.multiply(img,tiled),0.05)
 fade=Image.new('L',img.size,255);fd=ImageDraw.Draw(fade)
 for y in range(img.height):
  distance=max(300-y/S,y/S-1140,0)
  amount=round(255*min(1,distance/170))
  fd.line((0,y,img.width,y),fill=amount)
 img=Image.composite(paper,img,fade)
 layer=Image.new('RGBA',img.size,(0,0,0,0));d=ImageDraw.Draw(layer)
 pw=1500;left=-245;top=1100
 def xy(x,y):return ((left+x*pw)*S,(top+y*pw)*S)
 for key,alpha,width in [('l',28,1),('p',65,1.4)]:
  arr=chart[key]
  for i in range(0,len(arr),4):d.line([xy(*arr[i:i+2]),xy(*arr[i+2:i+4])],fill=(74,56,40,alpha),width=round(width*S))
 for x,y,m in zip(chart['s'][0::3],chart['s'][1::3],chart['s'][2::3]):
  cx,cy=xy(x,y);r=max(.7,(5.6-m)*.42)*S
  d.ellipse((cx-r,cy-r,cx+r,cy+r),fill=(74,56,40,65))
 engraving=Image.open(res/'drawable-nodpi/engraving_pisces_ink.webp')
 engraving=engraving.resize((pw*S,round(pw*engraving.height/engraving.width)*S),Image.Resampling.LANCZOS)
 ink=Image.new('RGBA',engraving.size,(74,56,40,0));ink.putalpha(engraving.getchannel('A').point(lambda a:round(a*.22)))
 layer.alpha_composite(ink,(left*S,top*S))
 # Clear central type area with a gentle reduction of background opacity only.
 mask=layer.getchannel('A')
 for y in range(img.height):
  factor=min(1,max(330-y/S,y/S-1100,0)/220)
  strip=mask.crop((0,y,W*S,y+1)).point(lambda a:round(a*factor))
  mask.paste(strip,(0,y))
 layer.putalpha(mask)
 return Image.alpha_composite(img.convert('RGBA'),layer).convert('RGB')

def hero_render(img):
 img=hero_background(img);d=ImageDraw.Draw(img)
 txt(d,(540,166),'ASTROLOGY, MADE PERSONAL','sans',24,GOLD,500,align='center',tracking=3.2)
 logo=Image.open(LOCKED/'Orbitara-Logo.png').convert('RGB').resize((192*S,192*S),Image.Resampling.LANCZOS)
 img.paste(logo,(444*S,430*S))
 txt(d,(540,680),'ORBITARA','brand',84,INK,400,align='center',tracking=8)
 txt(d,(540,896),'Your astrology','serif',122,INK,500,align='center')
 txt(d,(540,1023),'super app.','italic',128,GOLD,500,align='center')
 return img

def render(spec):
 dark=spec['theme']=='dark'; bg=DARK if dark else CREAM; fg=IVORY if dark else INK
 gold=DGOLD if dark else GOLD
 img=Image.new('RGB',(W*S,H*S),bg);d=ImageDraw.Draw(img)
 if spec.get('hero'):
  img=hero_render(img)
  path=ROOT/'final'/f"{spec['n']:02d}_final.png"
  img.resize((W,H),Image.Resampling.LANCZOS).save(path,format='PNG',icc_profile=PROFILE,optimize=True)
  assets=[REPO/'app/src/main/res/raw/sky_charts.json',REPO/'app/src/main/res/drawable-nodpi/engraving_pisces_ink.webp',REPO/'app/src/main/res/drawable-nodpi/paper_grain.webp',LOCKED/'Orbitara-Logo.png']
  return dict(**spec,rendered_panels=[],brand_assets=[dict(path=str(p),sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for p in assets],final_sha256=hashlib.sha256(path.read_bytes()).hexdigest())
 if spec.get('feature_showcase'):
  img=feature_showcase(img); path=ROOT/'final'/f"{spec['n']:02d}_final.png"
  img.resize((W,H),Image.Resampling.LANCZOS).save(path,format='PNG',icc_profile=PROFILE,optimize=True)
  return dict(**spec,rendered_panels=[],feature_assets=[dict(path=str(REPO/'app/src/main/res/drawable-nodpi'/a),sha256=hashlib.sha256((REPO/'app/src/main/res/drawable-nodpi'/a).read_bytes()).hexdigest()) for a,_,_ in [('engraving_draco_ink.webp','Horoscope','Daily sky notes'),('engraving_hercules_ink.webp','Palmistry','Read your hand'),('engraving_hounds_ink.webp','Compatibility','Understand your bond'),('engraving_lyra_ink.webp','Meditation','Make room to breathe'),('engraving_pegasus_ink.webp','Wellness','Sound and stillness'),('engraving_unicorn_ink.webp','Journal','Write it down')]],final_sha256=hashlib.sha256(path.read_bytes()).hexdigest())
 # The approved logo is used as provided, proportionally reduced, never redrawn or recoloured.
 logo=Image.open(LOCKED/'Orbitara-Logo.png').convert('RGB').resize((44*S,44*S),Image.Resampling.LANCZOS)
 img.paste(logo,(68*S,52*S))
 txt(d,(127,64),'ORBITARA','brand',25,fg,400,tracking=3.8)
 txt(d,(1008,67),spec['category'],'sans',20,gold,550,align='right',tracking=1.8)
 for k,line in enumerate(spec['lines']):
  kind='italic' if spec.get('italic')==k else 'serif'
  color=gold if spec.get('gold') and k==1 else fg
  txt(d,(540 if spec['align']=='center' else 72,129+k*99),line,kind,spec['size'],color,500,align=spec['align'])
 if spec.get('sub') and not spec.get('free_questions_badge'):
  align=spec.get('sub_align','left')
  txt(d,(540 if align=='center' else 72,spec.get('sub_y',342)),spec['sub'],'sans',28,'#BCB7AD' if dark else '#615B50',400,align=align)
 if spec.get('free_questions_badge'):
  img=free_questions_badge(img)
  d=ImageDraw.Draw(img)
 if spec.get('method_chips'):
  img=method_chips(img)
  d=ImageDraw.Draw(img)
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
