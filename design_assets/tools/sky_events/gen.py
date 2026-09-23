import ephem, math, datetime as dt, json
U=dt.timezone.utc
START=ephem.Date('2026/09/01'); END=ephem.Date('2029/01/01')
def d2(x): return ephem.Date(x).datetime().replace(tzinfo=U)
ev=[]
def add(**k): ev.append(k)
SIGNS=["Aries","Taurus","Gemini","Cancer","Leo","Virgo","Libra","Scorpio","Sagittarius","Capricorn","Aquarius","Pisces"]
def ecl_lon(body, date):
    body.compute(date, epoch=date)
    e=ephem.Ecliptic(body, epoch=date); return math.degrees(e.lon)%360
def sign(l): return SIGNS[int(l//30)]
# 1. equinoxes/solstices
d=START
while True:
    cands=[(ephem.next_vernal_equinox(d),'vernal'),(ephem.next_summer_solstice(d),'june'),(ephem.next_autumnal_equinox(d),'sept'),(ephem.next_winter_solstice(d),'dec')]
    t,k=min(cands,key=lambda x:x[0])
    if t>=END: break
    add(kind='season',key=k,t=d2(t)); d=ephem.Date(t+1)
# 2. full moons, supermoons, blue moons, harvest moon
NAMES={1:'Wolf Moon',2:'Snow Moon',3:'Worm Moon',4:'Pink Moon',5:'Flower Moon',6:'Strawberry Moon',7:'Buck Moon',8:'Sturgeon Moon',9:'Corn Moon',10:"Hunter's Moon",11:'Beaver Moon',12:'Cold Moon'}
d=START; fulls=[]
while True:
    t=ephem.next_full_moon(d)
    if t>=END: break
    m=ephem.Moon(); m.compute(t)
    dist_km=m.earth_distance*149597870.7
    fulls.append((t,dist_km,sign(ecl_lon(ephem.Moon(),t)))); d=ephem.Date(t+1)
for i,(t,km,sg) in enumerate(fulls):
    dtm=d2(t)
    same_month=[x for x in fulls if d2(x[0]).year==dtm.year and d2(x[0]).month==dtm.month]
    blue = len(same_month)==2 and same_month[1][0]==t
    add(kind='full',t=dtm,km=round(km),sign=sg,name=NAMES[dtm.month],blue=blue)
# harvest moon = full moon nearest Sept equinox
for y in (2026,2027,2028):
    eq=ephem.next_autumnal_equinox(f'{y}/1/1')
    near=min(fulls,key=lambda x:abs(x[0]-eq))
    for e in ev:
        if e['kind']=='full' and e['t']==d2(near[0]): e['name']='Harvest Moon'
# 3. retrogrades (Mercury, Venus, Mars, and outer for info) via daily longitude
def stations(body_cls,name,step=0.25):
    out=[]; d=ephem.Date(START-40); prev=None; prevs=None
    while d<END+40:
        b=body_cls(); l1=ecl_lon(b,d); b=body_cls(); l2=ecl_lon(b,ephem.Date(d+step))
        sp=((l2-l1+540)%360)-180
        s=sp<0
        if prevs is not None and s!=prevs:
            out.append((d2(d), 'rx' if s else 'direct', sign(l1)))
        prevs=s; d=ephem.Date(d+step)
    return out
retro={}
for cls,nm in [(ephem.Mercury,'Mercury'),(ephem.Venus,'Venus'),(ephem.Mars,'Mars')]:
    st=stations(cls,nm)
    retro[nm]=st
    for i,(t,k,sg) in enumerate(st):
        if k=='rx':
            end=next((x for x in st[i+1:] if x[1]=='direct'),None)
            if end and end[0]>=d2(START) and t<d2(END):
                add(kind='retro',planet=nm,t=t,end=end[0],sign=sg,endsign=end[2])
# 4. oppositions Mars Jupiter Saturn (elongation near 180): find max elongation
for cls,nm in [(ephem.Mars,'Mars'),(ephem.Jupiter,'Jupiter'),(ephem.Saturn,'Saturn')]:
    d=START; prev=None; rising=False
    vals=[]
    while d<END:
        b=cls(); b.compute(d); vals.append((d,abs(math.degrees(b.elong)))); d=ephem.Date(d+1)
    for i in range(1,len(vals)-1):
        if vals[i][1]>vals[i-1][1] and vals[i][1]>=vals[i+1][1] and vals[i][1]>170:
            b=cls(); b.compute(vals[i][0]); add(kind='opp',planet=nm,t=d2(vals[i][0]),mag=round(b.mag,1),sign=sign(ecl_lon(cls(),vals[i][0])))
# 5. conjunctions of bright planets < 1.2 deg, visible (elongation from sun > 15)
bods=[('Mercury',ephem.Mercury),('Venus',ephem.Venus),('Mars',ephem.Mars),('Jupiter',ephem.Jupiter),('Saturn',ephem.Saturn)]
for i in range(len(bods)):
    for j in range(i+1,len(bods)):
        n1,c1=bods[i]; n2,c2=bods[j]
        d=START; seq=[]
        while d<END:
            a=c1(); b=c2(); a.compute(d); b.compute(d)
            sep=math.degrees(ephem.separation(a,b)); seq.append((d,sep,abs(math.degrees(a.elong)),math.degrees(a.elong)))
            d=ephem.Date(d+0.5)
        for k in range(1,len(seq)-1):
            if seq[k][1]<seq[k-1][1] and seq[k][1]<=seq[k+1][1] and seq[k][1]<1.2 and seq[k][2]>15:
                add(kind='conj',a=n1,b=n2,t=d2(seq[k][0]),sep=round(seq[k][1],2),elong=round(seq[k][2]),evening=seq[k][3]>0)
# 6. meteor showers (IMO working list peaks; solar longitude based dates)
showers=[('Quadrantids',1,3,120,'Boötes'),('Lyrids',4,22,18,'Lyra'),('Eta Aquariids',5,6,50,'Aquarius'),('Perseids',8,12,100,'Perseus'),('Orionids',10,21,20,'Orion'),('Leonids',11,17,15,'Leo'),('Geminids',12,14,150,'Gemini')]
for y in (2026,2027,2028):
    for nm,mo,da,zhr,rad in showers:
        date=dt.datetime(y,mo,da,22,tzinfo=U)
        if date<d2(START) or date>=d2(END): continue
        m=ephem.Moon(); m.compute(ephem.Date(date)); ill=round(m.phase)
        add(kind='meteor',name=nm,t=date,zhr=zhr,radiant=rad,moon=ill)
ev.sort(key=lambda e:e['t'])
for e in ev:
    x=dict(e); x['t']=e['t'].strftime('%Y-%m-%d %H:%M UTC')
    if 'end' in x: x['end']=e['end'].strftime('%Y-%m-%d %H:%M UTC')
    print(x)
json.dump(ev,open('events.json','w'),default=str,indent=0)
