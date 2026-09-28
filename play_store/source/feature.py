import os, re
exec(open('gen2.py').read().split('R = REPO_SHOTS')[0])
W2,H2=2048,1000
home=os.path.join(SHOTS,"c_home_light.png"); askd=os.path.join(SHOTS,"c_ask_dark.png")
navy="#1F273C"
def ph(src,crop_y,x,y,width,dark):
    return phone2(src,crop_y=crop_y,x=x,y=y,width=width,dark=dark,cls="ondark").replace('9:30','4:10')
stars_svg=''.join(f'<circle cx="{(i*397)%W2}" cy="{(i*211)%H2}" r="{[0.9,1.2,1.6,2.1][i%4]}" fill="#F5EFE6" fill-opacity="{0.12+0.4*((i*37)%10)/10:.2f}"/>' for i in range(90) if not ((i*397)%W2<1000 and (i*211)%H2<760))
body=f'''
<div style="position:absolute;inset:0;background:radial-gradient(900px 700px at 76% 60%, #221d38, transparent 70%),radial-gradient(700px 500px at 20% 30%, #15131f, transparent 70%),#07070B"></div>
<svg style="position:absolute;inset:0" viewBox="0 0 {W2} {H2}">{stars_svg}
 <g fill="none" stroke="{T['gold']}">
  <ellipse cx="1380" cy="620" rx="1150" ry="250" transform="rotate(-8 1380 620)" stroke-width="2.4" stroke-opacity=".32"/>
  <ellipse cx="1300" cy="760" rx="1400" ry="420" transform="rotate(4 1300 760)" stroke-width="1.4" stroke-opacity=".18"/></g></svg>
<div style="position:absolute;left:140px;top:170px;width:880px;z-index:5">
  <div style="display:flex;align-items:center;gap:30px;margin-bottom:56px">
    <div style="width:92px;height:92px">{MARK.format(c=T['gold'])}</div>
    <div style="width:300px">{WORDMARK.format(c=T['candle'])}</div></div>
  <h1 style="font-family:Cormorant;font-weight:600;font-size:150px;line-height:.92;letter-spacing:-.022em;color:{T['candle']}">Your sky,<br><em style="font-style:italic;font-weight:500;color:{T['gold']}">read closely.</em></h1>
  <p style="font-family:DMSans;font-size:36px;line-height:1.4;color:#A9A6AE;margin-top:40px">Astrology, tarot and Orbitara Wellness,<br>in one calm app.</p>
</div>
{ph(askd,0,1500,300,480,True).replace('z-index:2','z-index:3')}
{ph(home,215,1110,170,560,False).replace('z-index:2','z-index:4')}
<div class="grain dark"></div>'''
html=f'<!doctype html><html><head><meta charset="utf-8"><style>{CSS} html,body,.frame{{width:{W2}px;height:{H2}px}}</style></head><body><div class="frame">{body}</div></body></html>'
open('html/feature.html','w').write(html); print('ok')
