"""Builds a runs.db with sample runs so screenshots show a lived-in app."""
import math, random, sqlite3, sys, time

random.seed(7)
CENTER = (40.7812, -73.9665)  # a park loop
M_PER_DEG_LAT = 111_320.0

def loop_points(distance_m, pace_s_per_km, step_m=10.0):
    a, b = 520.0, 300.0  # ellipse radii in metres
    perim = math.pi * (3 * (a + b) - math.sqrt((3 * a + b) * (a + 3 * b)))
    n = int(distance_m / step_m)
    pts, t = [], 0.0
    for i in range(n + 1):
        th = 2 * math.pi * (i * step_m / perim)
        wob = 1 + 0.03 * math.sin(th * 7)
        x, y = a * math.cos(th) * wob, b * math.sin(th) * wob
        lat = CENTER[0] + y / M_PER_DEG_LAT
        lon = CENTER[1] + x / (M_PER_DEG_LAT * math.cos(math.radians(CENTER[0])))
        pace = pace_s_per_km * (1 + 0.06 * math.sin(i / 37.0) + random.uniform(-0.03, 0.03))
        if i:
            t += step_m / 1000.0 * pace
        pts.append((lat, lon, int(t * 1000)))
    return pts

def fastest(pts, target, step_m=10.0):
    k = int(round(target / step_m))
    if len(pts) <= k:
        return None
    return min(pts[j][2] - pts[j - k][2] for j in range(k, len(pts)))

def main(path):
    db = sqlite3.connect(path)
    db.execute("""CREATE TABLE runs (id INTEGER PRIMARY KEY AUTOINCREMENT, start_time INTEGER NOT NULL,
        duration_ms INTEGER NOT NULL, distance_m REAL NOT NULL, best_1k_ms INTEGER, best_5k_ms INTEGER,
        best_10k_ms INTEGER, route TEXT)""")
    now = time.time()
    plan = [  # (days ago, km, pace s/km)
        (44, 4.2, 372), (41, 5.0, 365), (38, 3.1, 350), (34, 6.4, 368), (30, 5.0, 352),
        (27, 7.2, 371), (23, 5.0, 344), (20, 3.5, 333), (16, 8.1, 362), (13, 5.0, 341),
        (9, 10.2, 358), (6, 4.0, 329), (3, 6.0, 345), (1, 5.3, 336),
    ]
    for days, km, pace in plan:
        start_ms = int((now - days * 86400) * 1000)
        start_ms -= start_ms % 3_600_000
        start_ms += 7 * 3_600_000 // 24
        pts = loop_points(km * 1000, pace)
        route = ";".join(f"0,{la:.6f},{lo:.6f},{t}" for la, lo, t in pts)
        dist = (len(pts) - 1) * 10.0
        db.execute(
            "INSERT INTO runs (start_time, duration_ms, distance_m, best_1k_ms, best_5k_ms, best_10k_ms, route) VALUES (?,?,?,?,?,?,?)",
            (start_ms, pts[-1][2], dist, fastest(pts, 1000), fastest(pts, 5000), fastest(pts, 10000), route),
        )
    db.execute("PRAGMA user_version = 1")
    db.commit()
    db.close()

if __name__ == "__main__":
    main(sys.argv[1])
