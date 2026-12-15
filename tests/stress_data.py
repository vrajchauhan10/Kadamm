#!/usr/bin/env python3
"""Writes a made-up history (nobody's real data) as Kadamm's saved files, for trying long histories: stress_data.py N DIR"""
import json, random, sys, os, datetime as dt
from xml.sax.saxutils import escape
n, out = int(sys.argv[1]), sys.argv[2]; os.makedirs(out, exist_ok=True); r = random.Random(7)
now = dt.datetime.now().replace(microsecond=0); per = 6.5; start = now - dt.timedelta(days=n / per); S = []; days = {}
for i in range(n):
    b = start + dt.timedelta(days=i / per + r.random() * .08); b = min(b, now - dt.timedelta(minutes=70)); run = r.random() < .03; gps = i % 40 == 0
    mins = r.randint(25, 60) if gps else r.randint(4, 35); e = b + dt.timedelta(minutes=mins); ms = mins * 60000; steps = mins * r.randint(85, 118); km = round(steps * .00072, 3); sid = int(e.timestamp() * 1000)
    day = b.strftime('%Y-%m-%d'); days[day] = days.get(day, 2500) + steps
    o = dict(id=sid, startTimeMs=sid - ms, endTimeMs=sid, day=day, date=e.strftime('%a, %-d %b %Y'), time=e.strftime('%-I:%M %p').lower(), type='Run' if run else 'Walk', activityMode='outdoor',
        activityLabel='Outdoor walk · imported from Test', imported=not gps, importId='%032x' % r.getrandbits(128), source='Test', durationMs=ms, movingMs=ms, distanceKm=km, distanceEstimated=False, steps=steps, stepsAvailable=True,
        walkDistanceKm=0 if run else km, runDistanceKm=km if run else 0, walkDurationMs=0 if run else ms, runDurationMs=ms if run else 0, calories=int(km * 60), route='[]', weather=dict(t=27.4, feel=29.1, rh=61, wind=8.3, code=2), hrChecked=True, hrAfterChecked=True, hcSyncedAt=sid + 7 * 3600000)
    if r.random() < .6: o['hr'] = [[s, r.randint(88, 141)] for s in range(0, mins * 60, 15)]; o['hrSource'] = 'Test'
    if gps:
        la, lo = 10 + r.randint(0, 9) * .01, 10.0; pts = []
        for s in range(0, mins * 60, 5): la += r.uniform(-.00002, .00007); lo += r.uniform(-.00002, .00007); pts.append(dict(lat=round(la, 6), lon=round(lo, 6), s=s, a=round(40 + r.random() * 4, 1)))
        o['route'] = json.dumps(pts, separators=(',', ':')); o['hcMin'] = [[m * 60, r.randint(80, 125)] for m in range(mins)]
    S.append(o)
def xml(name, kv): open(f'{out}/{name}.xml', 'w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + ''.join(f'    <{t} name="{k}" value="{v}" />\n' if t != 'string' else f'    <string name="{k}">{escape(v, {chr(34): "&quot;"})}</string>\n' for t, k, v in kv) + '</map>\n')
xml('kadamm_history', [('string', 'sessions', json.dumps(S, separators=(',', ':'), ensure_ascii=False))]); xml('kadamm_steps', [('string', 'days', json.dumps(days))]); xml('kadamm_account', [('boolean', 'guest', 'true')])
xml('kadamm_settings', [('boolean', 'stepPermAsked', 'true'), ('int', 'ageYears', 35), ('int', 'stepGoal', 8000), ('long', 'introAt', int(now.timestamp() * 1000))])
print(n, 'sessions', len(days), 'days', os.path.getsize(f'{out}/kadamm_history.xml') // 1000000, 'MB')
