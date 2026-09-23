import json, datetime as dt
ev=json.load(open('events.json'))
def P(t): return dt.datetime.fromisoformat(t)
def ts(t): return int(P(t).timestamp())
def md(t): return P(t).strftime('%b %-d')
def esc(x): return x.replace('\\','\\\\').replace('"','\\"').replace('$','\\$')
out=[]
def E(id,title,sub,start,end,typ,desc,impact,day=False):
    out.append((ts(start) if not day else None, start, end, id,title,sub,typ,desc,impact,day))
SUPER=361500
fulls=[e for e in ev if e['kind']=='full']
closest={}
for e in fulls:
    y=P(e['t']).year
    if y not in closest or e['km']<closest[y]['km']: closest[y]=e
eclipse_full={'2028-01-12','2028-07-06','2028-12-31'}
SEASON={
 'vernal':("March equinox","Spring begins in the north, autumn in the south","The Sun crosses the equator heading north and day and night are close to equal everywhere on Earth.","The Sun enters Aries, the start of the astrological year. A natural point to begin something new and give it your full energy."),
 'june':("June solstice","Longest day in the north, shortest in the south","The Sun reaches its most northerly point in the sky. In the Northern Hemisphere this is the longest day of the year; in the Southern Hemisphere, the shortest.","The Sun enters Cancer. Attention turns to home, family and the people who make you feel safe."),
 'sept':("September equinox","Autumn begins in the north, spring in the south","The Sun crosses the equator heading south and day and night are close to equal everywhere on Earth.","The Sun enters Libra. A season for balance, fairness and the relationships you rely on."),
 'dec':("December solstice","Shortest day in the north, longest in the south","The Sun reaches its most southerly point in the sky. In the Northern Hemisphere this is the shortest day of the year; in the Southern Hemisphere, the longest.","The Sun enters Capricorn. A season for long-term plans, commitment and steady work."),
}
MOON_IMPACT="A full Moon brings things to a head. Feelings run higher than usual, and what has been building for the past two weeks tends to come into the open. Good for finishing and letting go; less good for starting."
SIGN_TONE={"Aries":"courage and independence","Taurus":"comfort, money and the body","Gemini":"conversation and ideas","Cancer":"home and family","Leo":"pride, play and being seen","Virgo":"health, work and small details","Libra":"relationships and fairness","Scorpio":"intimacy, trust and what is hidden","Sagittarius":"travel, beliefs and freedom","Capricorn":"career and responsibility","Aquarius":"friends, community and the future","Pisces":"rest, dreams and compassion"}
for e in ev:
    k=e['kind']
    if k=='season':
        t,sub,d,imp=SEASON[e['key']]
        E(f"season_{e['t'][:10]}",t,sub,e['t'],None,'EQUINOX',d,imp)
    elif k=='full':
        if e['t'][:10] in eclipse_full: continue
        sup=e['km']<SUPER
        extra=[]
        if sup: extra.append("Supermoon")
        if e['blue']: extra.append("Blue Moon")
        sub=e['name']+("" if not extra else " · "+", ".join(extra))
        desc=f"The {e['name']} is full in {e['sign']}, {e['km']:,} km from Earth."
        if sup:
            desc+=" That is close to the Moon's nearest point, so it looks slightly bigger and brighter than an average full Moon."
            if closest[P(e['t']).year]['t']==e['t']: desc+=f" It is the closest full Moon of {P(e['t']).year}."
        if e['name']=='Harvest Moon': desc+=" The Harvest Moon is the full Moon closest to the September equinox."
        if e['blue']: desc+=" It is the second full Moon in the same calendar month, which is what a Blue Moon means."
        imp=MOON_IMPACT+f" In {e['sign']}, the focus is {SIGN_TONE[e['sign']]}."
        E(f"full_{e['t'][:10]}",f"Full Moon in {e['sign']}",sub,e['t'],None,'SUPERMOON' if sup else 'FULL_MOON',desc,imp)
    elif k=='retro':
        p=e['planet']
        span=f"{md(e['t'])} – {md(e['end'])}"
        where=e['sign'] if e['sign']==e['endsign'] else f"{e['sign']} and {e['endsign']}"
        days=(P(e['end'])-P(e['t'])).days
        desc=f"{p} appears to move backwards against the stars for {days} days, in {where}. It is an optical effect of Earth overtaking, or being overtaken by, {p} in its orbit."
        imp={"Mercury":"Traditionally a time to review rather than start: check messages twice, back up files, expect travel delays and old contacts to resurface. Good for finishing, editing and reconnecting.",
             "Venus":"Traditionally a time to review love and money rather than make big moves in either. Old flames and past spending habits tend to come back up for reconsideration.",
             "Mars":"Traditionally a time when energy turns inward. Projects stall and tempers run short; better for rethinking plans than forcing them."}[p]
        E(f"rx_{p.lower()}_{e['t'][:10]}",f"{p} retrograde",f"In {where}",e['t'],e['end'],'RETROGRADE',desc,imp)
    elif k=='opp':
        p=e['planet']
        desc=f"Earth passes between the Sun and {p}. {p} rises at sunset, is up all night and is at its brightest of the year (magnitude {e['mag']}), in {e['sign']}."
        imp=f"An opposition is a peak: whatever {p} stands for in your life reaches full visibility. With {p} in {e['sign']}, the theme is {SIGN_TONE[e['sign']]}."
        E(f"opp_{p.lower()}_{e['t'][:10]}",f"{p} at opposition",f"Brightest of the year · up all night",e['t'],None,'OPPOSITION',desc,imp)
    elif k=='conj':
        a,b=e['a'],e['b']; when="after sunset, in the west" if e['evening'] else "before sunrise, in the east"
        sep=round(e['sep'],1)
        size="close enough to cover both with a fingertip held at arm's length" if sep<=0.7 else "about a finger's width apart at arm's length"
        desc=f"{a} and {b} pass {sep}° apart in the sky, {size}. Look {when}."
        imp=f"When {a} and {b} meet, their themes blend. Expect the parts of life they rule to be tied together for a few days."
        E(f"conj_{a.lower()}_{b.lower()}_{e['t'][:10]}",f"{a} meets {b}",f"{round(e['sep'],1)}° apart · {'evening' if e['evening'] else 'morning'} sky",e['t'],None,'CONJUNCTION',desc,imp)
    elif k=='meteor':
        m=e['moon']
        cond="dark skies, the Moon is thin" if m<35 else ("the Moon is half lit, so expect fewer faint meteors" if m<70 else "a bright Moon will wash out the fainter meteors")
        desc=f"The {e['name']} peak tonight, radiating from {e['radiant']}. Under a dark sky you can see up to about {e['zhr']} an hour at best; {cond}. Look after midnight, away from city lights."
        imp="Meteor showers are traditionally read as a time of sudden ideas and news arriving fast. A good night to write down what you want next."
        E(f"meteor_{e['name'].lower().replace(' ','_')}_{e['t'][:4]}",f"{e['name'][:-1] if e['name'].endswith('s') else e['name']} meteor shower",f"Up to {e['zhr']} an hour · {'dark sky' if m<35 else ('half Moon' if m<70 else 'bright Moon')}",e['t'],None,'METEOR_SHOWER',desc,imp,day=True)
# eclipses (NASA Five Millennium Canon; verified against lunar latitude at syzygy)
EC=[
 ('2027-02-06 15:56','SOLAR_ECLIPSE',"Annular solar eclipse","A ring of sunlight over South America and West Africa","The Moon covers the centre of the Sun, leaving a bright ring. The ring is seen along a path across Chile, Argentina, the Atlantic and West Africa; much of South America and Africa see a partial eclipse. Never look at the Sun without proper eclipse glasses.","Solar eclipses are read as fresh starts that arrive before you feel ready. Something new opens in the area of life ruled by Aquarius: friends, groups and plans for the future."),
 ('2027-08-02 10:05','SOLAR_ECLIPSE',"Total solar eclipse","Up to 6 minutes of totality over Spain, North Africa and Egypt","One of the longest total eclipses of the century. Totality crosses southern Spain, Morocco, Algeria, Tunisia, Libya, Egypt (over six minutes at Luxor), Saudi Arabia and Yemen. Europe, Africa and the Middle East see a partial eclipse. Never look at the Sun without proper eclipse glasses.","A total eclipse in Leo is read as a turning point for confidence, creativity and being seen. Beginnings made around now tend to matter for years."),
 ('2028-01-12 04:03','LUNAR_ECLIPSE',"Partial lunar eclipse","A small bite from the Wolf Moon, seen from the Americas, Europe and Africa","A small part of the full Moon passes through Earth's shadow. Visible where the Moon is up: the Americas, Europe and Africa.","Lunar eclipses bring endings and release. In Cancer, the focus is home, family and old emotional patterns."),
 ('2028-01-26 15:12','SOLAR_ECLIPSE',"Annular solar eclipse","A ring of sunlight over Ecuador, Peru, Brazil, Spain and Portugal","The Moon covers the centre of the Sun, leaving a bright ring along a path from Ecuador and Peru across Brazil and the Atlantic to Portugal and Spain at sunset. The Americas and Western Europe see a partial eclipse. Never look at the Sun without proper eclipse glasses.","A solar eclipse in Aquarius opens a new chapter with friends, communities and your hopes for the future."),
 ('2028-07-06 18:10','LUNAR_ECLIPSE',"Partial lunar eclipse","Seen from Africa, Asia and Australia","Part of the full Moon passes through Earth's shadow. Visible where the Moon is up: Africa, Europe in the east, Asia and Australia.","Lunar eclipses bring endings and release. In Capricorn, the focus is work, ambition and responsibilities you have outgrown."),
 ('2028-07-22 03:01','SOLAR_ECLIPSE',"Total solar eclipse","Totality over Australia, including Sydney, and New Zealand","The path of totality crosses Western Australia, the Northern Territory, Queensland and New South Wales, passing over Sydney, then the South Island of New Zealand. All of Australia and New Zealand see at least a partial eclipse. Never look at the Sun without proper eclipse glasses.","A total eclipse in Cancer is read as a new beginning at home and in family life, one whose effects unfold over the following year."),
 ('2028-12-31 16:48','LUNAR_ECLIPSE',"Total lunar eclipse","A red Moon on New Year's Eve, and a Blue Moon",'The whole full Moon passes into Earth\'s shadow and turns copper-red. Visible where the Moon is up: Europe, Africa, Asia and Australia. It is also the second full Moon of December, a Blue Moon.',"A total lunar eclipse in Cancer closes a chapter at home and in family life, right as the year turns."),
]
for t,typ,title,sub,desc,imp in EC:
    E(f"eclipse_{t[:10]}",title,sub,t+':00+00:00',None,typ,desc,imp)
out.sort(key=lambda x:P(x[1]))
lines=[]
for tsv,start,end,id,title,sub,typ,desc,imp,day in out:
    if day:
        d=P(start); when=f"night(LocalDate.of({d.year}, {d.month}, {d.day}))"
    else:
        when=f"at({ts(start)}L" + (f", {ts(end)}L" if end else "") + ")"
    lines.append(f'        ev("{id}", "{esc(title)}", "{esc(sub)}", {when}, EventType.{typ},\n            "{esc(desc)}",\n            "{esc(imp)}"),')
open('events_kt.txt','w').write("\n".join(lines))
print(len(out))
