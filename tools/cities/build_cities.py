"""Builds app/src/main/assets/cities.tsv from the GeoNames cities5000 dump (CC BY 4.0)
or compiles an existing cities.tsv into a pre-packaged SQLite FTS4 database (assets/cities.db).

Usage:
    # From GeoNames dump:
    python3 tools/cities/build_cities.py cities5000.txt app/src/main/assets/cities.tsv

    # Compile TSV -> pre-packaged SQLite FTS4 DB:
    python3 tools/cities/build_cities.py --compile-db app/src/main/assets/cities.tsv app/src/main/assets/cities.db [app/src/main/java/com/example/fajr/data/CitiesDatabase.kt]
"""
import os
import re
import sqlite3
import subprocess
import sys
import tempfile
import unicodedata

AR_RE = re.compile(r'^[\u0600-\u06FF][\u0600-\u06FF\s\-\.\u200c\u200f]*$')
CURATED_RE = re.compile(
    r'CityItem\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*(-?[0-9.]+)\s*,\s*(-?[0-9.]+)'
)


def norm(t: str) -> str:
    d = unicodedata.normalize('NFD', t.lower())
    out = []
    for c in d:
        cat = unicodedata.category(c)
        cp = ord(c)
        if cat == 'Mn':
            continue
        if c in ('\u0640', '\u200c', '\u200f') or (0x064B <= cp <= 0x065F):
            continue
        if c in ('أ', 'إ', 'آ', 'ٱ'):
            out.append('ا')
        elif c == 'ة':
            out.append('ه')
        elif c == 'ى':
            out.append('ي')
        elif c in ("'", '\u2018', '\u2019', '\u02BB'):
            continue
        else:
            out.append(c)
    return ''.join(out).strip()


def resolve_countries_via_java(codes):
    """Use JDK Locale("", cc).getDisplayCountry(ar/en) so country names match Android/Java exactly."""
    java_src = r'''
import java.util.Locale;
public class CountryNames {
    public static void main(String[] args) {
        Locale ar = new Locale("ar");
        Locale en = Locale.ENGLISH;
        for (String cc : args) {
            String cAr = new Locale("", cc).getDisplayCountry(ar);
            String cEn = new Locale("", cc).getDisplayCountry(en);
            if (cAr.trim().isEmpty()) cAr = cc;
            if (cEn.trim().isEmpty()) cEn = cc;
            System.out.println(cc + "\t" + cAr + "\t" + cEn);
        }
    }
}
'''
    mapping = {}
    sorted_codes = sorted(codes)
    with tempfile.TemporaryDirectory() as td:
        src = os.path.join(td, 'CountryNames.java')
        with open(src, 'w', encoding='utf-8') as f:
            f.write(java_src)
        subprocess.check_call(['javac', src])
        # Pass codes in chunks to avoid ARG_MAX
        for i in range(0, len(sorted_codes), 100):
            chunk = sorted_codes[i:i + 100]
            out = subprocess.check_output(
                ['java', '-cp', td, 'CountryNames'] + chunk,
                text=True,
                encoding='utf-8',
            )
            for line in out.splitlines():
                parts = line.split('\t')
                if len(parts) == 3:
                    mapping[parts[0]] = (parts[1], parts[2])
    return mapping


def load_curated_coords(kt_path):
    coords = []
    if kt_path and os.path.exists(kt_path):
        with open(kt_path, encoding='utf-8') as f:
            text = f.read()
        for m in CURATED_RE.finditer(text):
            coords.append((float(m.group(5)), float(m.group(6))))
    return coords


def compile_db(tsv_path, db_path, kt_path=None):
    curated = load_curated_coords(kt_path)
    print(f'Loaded {len(curated)} curated city coordinates for 0.1-deg deduplication')
    rows_raw = []
    codes = set()
    with open(tsv_path, encoding='utf-8') as f:
        for line in f:
            p = line.rstrip('\n').split('\t')
            if len(p) < 6:
                continue
            try:
                lat = float(p[3])
                lon = float(p[4])
            except ValueError:
                continue
            if any(abs(clat - lat) < 0.1 and abs(clon - lon) < 0.1 for clat, clon in curated):
                continue
            cc = p[2]
            codes.add(cc)
            name_en = p[0]
            name_ar = p[1] if p[1] else name_en
            pop = int(p[5]) if p[5].isdigit() else 0
            rows_raw.append((name_ar, name_en, cc, lat, lon, pop))

    country_map = resolve_countries_via_java(codes)
    if os.path.exists(db_path):
        os.remove(db_path)

    conn = sqlite3.connect(db_path)
    cur = conn.cursor()
    cur.execute('PRAGMA journal_mode=DELETE;')
    cur.execute('PRAGMA page_size=4096;')
    cur.execute('''
        CREATE TABLE countries (
            cc TEXT PRIMARY KEY,
            name_ar TEXT NOT NULL,
            name_en TEXT NOT NULL
        )
    ''')
    cur.execute('''
        CREATE TABLE cities (
            id INTEGER PRIMARY KEY,
            name_ar TEXT NOT NULL,
            name_en TEXT NOT NULL,
            cc TEXT NOT NULL,
            lat REAL NOT NULL,
            lon REAL NOT NULL
        )
    ''')
    cur.execute('''
        CREATE VIRTUAL TABLE cities_fts USING fts4(
            content="",
            name_ar_norm,
            name_en_norm,
            country_ar_norm,
            country_en_norm,
            tokenize=simple
        )
    ''')

    country_rows = [(cc, vals[0], vals[1]) for cc, vals in sorted(country_map.items())]
    cur.executemany('INSERT INTO countries (cc, name_ar, name_en) VALUES (?, ?, ?)', country_rows)

    rows_raw.sort(key=lambda r: -r[5])
    city_rows = []
    fts_rows = []
    for idx, (name_ar, name_en, cc, lat, lon, _pop) in enumerate(rows_raw, start=1):
        c_ar, c_en = country_map.get(cc, (cc, cc))
        # Store blank string for name_ar when identical to name_en to save space.
        city_rows.append((idx, '' if name_ar == name_en else name_ar, name_en, cc, lat, lon))
        fts_rows.append((idx, '' if name_ar == name_en else norm(name_ar), norm(name_en), norm(c_ar), norm(c_en)))
    cur.executemany(
        'INSERT INTO cities (id, name_ar, name_en, cc, lat, lon) VALUES (?, ?, ?, ?, ?, ?)',
        city_rows,
    )
    cur.executemany(
        'INSERT INTO cities_fts (docid, name_ar_norm, name_en_norm, country_ar_norm, country_en_norm) VALUES (?, ?, ?, ?, ?)',
        fts_rows,
    )
    conn.commit()
    cur.execute('VACUUM')
    conn.close()
    print(f'Wrote {len(city_rows)} rows to {db_path} ({os.path.getsize(db_path)} bytes)')


def build_tsv(geonames_path, out_tsv):
    rows = []
    with open(geonames_path, encoding='utf8') as f:
        for line in f:
            p = line.rstrip('\n').split('\t')
            name = p[2] or p[1]
            alts = [x for x in p[3].split(',') if x and AR_RE.match(x)]
            rows.append((name, alts[0] if alts else '', p[8], p[4][:8], p[5][:8], p[14]))
    rows.sort(key=lambda r: -int(r[5] or 0))
    with open(out_tsv, 'w', encoding='utf8', newline='\n') as f:
        for r in rows:
            f.write('\t'.join(r) + '\n')
    print(len(rows), 'cities')


if __name__ == '__main__':
    if len(sys.argv) >= 4 and sys.argv[1] == '--compile-db':
        kt = sys.argv[4] if len(sys.argv) >= 5 else None
        compile_db(sys.argv[2], sys.argv[3], kt)
    elif len(sys.argv) >= 3:
        build_tsv(sys.argv[1], sys.argv[2])
    else:
        print(__doc__, file=sys.stderr)
        sys.exit(2)
