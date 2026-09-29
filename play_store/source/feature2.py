import os
exec(open('gen2.py').read().split('R = REPO_SHOTS')[0])
W2,H2=2048,1000
home=os.path.join(SHOTS,"c_home_light.png"); askd=os.path.join(SHOTS,"c_ask_dark.png")
eng="/home/user/Orbitara/app/src/main/res/drawable-nodpi/engraving_pegasus_ink.webp"
ISL='''<svg viewBox="0 0 120 30" class="ios"><g fill="{c}"><rect x="0" y="17" width="5" height="8" rx="1.3"/><rect x="8" y="12" width="5" height="13" rx="1.3"/><rect x="16" y="7" width="5" height="18" rx="1.3"/><rect x="24" y="2" width="5" height="23" rx="1.3"/>
<path d="M50 25 l-4.5-5 a6.5 6.5 0 0 1 9 0z M42 16.5 a11.5 11.5 0 0 1 16 0 l-2.6 2.8 a7.8 7.8 0 0 0-10.8 0z M38 12 a17.5 17.5 0 0 1 24 0 l-2.6 2.8 a13.8 13.8 0 0 0-18.8 0z"/>
<rect x="72" y="5" width="38" height="19" rx="5.5" fill="none" stroke="{c}" stroke-opacity=".45" stroke-width="2"/><rect x="75" y="8" width="28" height="13" rx="3"/><path d="M112.5 11.5 a3 3 0 0 1 0 6z" fill-opacity=".45"/></g></svg>'''
def iphone(src,crop_y,x,y,w,dark,z):
    capw=Image.open(src).width; bez=int(w*0.045); sw=w-2*bez; sc=sw/capw; sh=int(sw*2.1667)
    st=int(sw*0.13); bg=T['obsidian'] if dark else T['parchment']; fg=T['candle'] if dark else T['ink']
    return f'''<div class="ip" style="left:{x}px;top:{y}px;width:{w}px;height:{sh+2*bez}px;padding:{bez}px;border-radius:{int(w*0.165)}px;z-index:{z}">
 <div class="ips" style="border-radius:{int(w*0.135)}px;background:{bg}">
  <img src="file://{src}" style="top:{st-int(crop_y*sc)}px;width:{sw}px">
  <div class="ibar" style="height:{st}px;background:{bg};color:{fg};font-size:{int(sw*0.043)}px;padding:0 {int(sw*0.09)}px 0 {int(sw*0.11)}px"><b>9:41</b>{ISL.format(c=fg).replace('class="ios"',f'class="ios" style="width:{int(sw*0.19)}px"')}</div>
  <div class="island" style="width:{int(sw*0.33)}px;height:{int(sw*0.095)}px;top:{int(sw*0.03)}px;margin-left:-{int(sw*0.165)}px"></div>
 </div></div>'''
css=CSS+'''
.ip{position:absolute;background:linear-gradient(135deg,#d9d6d0 0%,#8f8c86 12%,#e8e5df 30%,#77746f 55%,#cfccc6 80%,#8a8781 100%);
 box-shadow:0 60px 90px -30px rgba(60,45,20,.40),0 25px 40px -20px rgba(60,45,20,.30),inset 0 0 0 2px rgba(255,255,255,.35)}
.ip:before{content:"";position:absolute;inset:6px;border-radius:inherit;background:#0b0b0d}
.ips{position:relative;width:100%;height:100%;overflow:hidden;z-index:1}
.ips img{position:absolute;left:0}
.ibar{position:absolute;top:0;left:0;right:0;display:flex;align-items:center;justify-content:space-between;z-index:2;font-family:-apple-system,DMSans;letter-spacing:-.01em}
.ibar b{font-weight:600}
.island{position:absolute;left:50%;background:#000;border-radius:999px;z-index:3}
'''
body=f'''
<div style="position:absolute;inset:0;background:radial-gradient(1100px 800px at 72% 55%,#FBF8F2,transparent 70%),#EFE9DC"></div>
<img src="file://{eng}" style="position:absolute;left:1180px;top:40px;width:900px;opacity:.16">
<div style="position:absolute;left:150px;top:196px;width:900px;z-index:5">
  <div style="display:flex;align-items:center;gap:26px;margin-bottom:60px">
    <div style="width:78px;height:78px">{MARK.format(c=T['bronze'])}</div>
    <div style="width:250px">{WORDMARK.format(c=T['ink'])}</div></div>
  <h1 style="font-family:Cormorant;font-weight:600;font-size:124px;line-height:.95;letter-spacing:-.022em;color:{T['ink']}">One app for every<br><em style="font-style:italic;font-weight:500;color:{T['bronze']}">astrological need.</em></h1>
  <p style="font-family:DMSans;font-size:32px;line-height:1.5;color:{T['umber']};margin-top:44px;letter-spacing:.01em">Daily readings &nbsp;·&nbsp; Birth chart &nbsp;·&nbsp; Tarot &nbsp;·&nbsp; Compatibility<br>and Orbitara Wellness</p>
</div>
{iphone(askd,0,1560,250,440,True,2)}
{iphone(home,215,1150,120,500,False,3)}
<div class="grain"></div>'''
open('html/feature2.html','w').write(f'<!doctype html><html><head><meta charset="utf-8"><style>{css} html,body,.frame{{width:{W2}px;height:{H2}px}}</style></head><body><div class="frame">{body}</div></body></html>')
