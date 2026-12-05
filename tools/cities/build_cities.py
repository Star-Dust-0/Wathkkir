"""Builds app/src/main/assets/cities.tsv from the GeoNames cities15000 dump (CC BY 4.0).

    curl -O https://download.geonames.org/export/dump/cities15000.zip && unzip cities15000.zip
    python3 tools/cities/build_cities.py cities15000.txt app/src/main/assets/cities.tsv

Columns: English name, Arabic name (blank when GeoNames has none), ISO country code, latitude, longitude, population.
"""
import re, sys
ar = re.compile(r'^[\u0600-\u06FF][\u0600-\u06FF\s\-\.\u200c\u200f]*$')
rows = []
for line in open(sys.argv[1], encoding='utf8'):
    p = line.rstrip('\n').split('\t')
    name = p[2] or p[1]
    alts = [x for x in p[3].split(',') if x and ar.match(x)]
    rows.append((name, alts[0] if alts else '', p[8], p[4][:8], p[5][:8], p[14]))
rows.sort(key=lambda r: -int(r[5] or 0))
with open(sys.argv[2], 'w', encoding='utf8', newline='\n') as f:
    for r in rows:
        f.write('\t'.join(r) + '\n')
print(len(rows), 'cities')
