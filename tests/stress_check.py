#!/usr/bin/env python3
"""Compares every session in a pulled kadamm_sessions.db with the kadamm_history.xml it came from: stress_check.py DIR"""
import sqlite3, json, gzip, sys, xml.etree.ElementTree as E
d = sys.argv[1]; src = {o['id']: o for o in json.loads(E.parse(d + '/kadamm_history.xml').find("string[@name='sessions']").text)}
db = sqlite3.connect(d + '/kadamm_sessions.db'); big = dict(db.execute('SELECT id,data FROM big')); bad = 0; seen = set()
for i, light in db.execute('SELECT id,light FROM s'):
    o = json.loads(light); o.pop('_big', None); o.update(json.loads(gzip.decompress(big[i])) if i in big else {}); seen.add(i); bad += o != src.get(i)
print(len(src), 'in the old text,', len(seen), 'in the database,', len(set(src) - seen), 'missing,', bad, 'different'); sys.exit(bool(bad or set(src) - seen))
