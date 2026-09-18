#!/usr/bin/env python3
"""Opt-in live probe: public Place de la République, never a user's home.

Uses the app's 0.4.1 waypoint formula and road bicycle profile. Results are
provider responses, not a certification of road access or cycling conditions.
"""
import argparse
import datetime
import json
import math
import pathlib
import time
import urllib.error
import urllib.parse
import urllib.request


def destination(lat, lon, metres, bearing):
    distance, angle = metres / 6371000.0, math.radians(bearing)
    lat, lon = math.radians(lat), math.radians(lon)
    out_lat = math.asin(math.sin(lat) * math.cos(distance) +
                        math.cos(lat) * math.sin(distance) * math.cos(angle))
    out_lon = lon + math.atan2(math.sin(angle) * math.sin(distance) * math.cos(lat),
                               math.cos(distance) - math.sin(lat) * math.sin(out_lat))
    return math.degrees(out_lat), (math.degrees(out_lon) + 540) % 360 - 180


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=pathlib.Path, required=True)
    parser.add_argument('--distance-km', type=float, default=200)
    parser.add_argument('--timeout', type=float, default=60)
    parser.add_argument('--variant', type=int, choices=range(5), default=0)
    args = parser.parse_args()
    if not (0.5 <= args.distance_km <= 200 and 1 <= args.timeout <= 60):
        parser.error('Distance 0.5–200 km; timeout 1–60 s.')
    origin = (48.8674, 2.3637)
    radius = args.distance_km * 1000 / 4.4
    bearing = args.variant * 72
    points = [origin, destination(*origin, radius, bearing - 40),
              destination(*origin, radius * 1.2, bearing),
              destination(*origin, radius, bearing + 40), origin]
    params = dict(lonlats='|'.join(f'{lon},{lat}' for lat, lon in points),
                  profile='fastbike-verylowtraffic', alternativeidx='0', format='geojson',
                  **{'profile:allow_steps': '0', 'profile:allow_ferries': '0',
                     'profile:allow_motorways': '0', 'profile:add_beeline': '0'})
    url = 'https://brouter.de/brouter?' + urllib.parse.urlencode(params)
    args.output.mkdir(parents=True, exist_ok=True)
    result = {'checked_at': datetime.datetime.now(datetime.timezone.utc).isoformat(),
              'origin': 'Place de la République, Paris (public test location)',
              'requested_distance_km': args.distance_km, 'variant': args.variant, 'parameters': params,
              'timeout_seconds': args.timeout, 'status': 'pending'}
    start = time.monotonic()
    try:
        request = urllib.request.Request(url, headers={
            'User-Agent': 'ProgrammeSport/0.4.1 (public route verification)',
            'Accept': 'application/json'})
        with urllib.request.urlopen(request, timeout=args.timeout) as response:
            data = response.read(4_000_001)
            if len(data) > 4_000_000:
                raise ValueError('Response larger than the app limit')
            result['http_status'] = response.status
        decoded = json.loads(data)
        props = decoded['features'][0]['properties']
        result.update(status='received', bytes=len(data),
                      distance_m=props.get('track-length'),
                      creator=props.get('creator'), profile=props.get('name'),
                      points=len(decoded['features'][0]['geometry']['coordinates']))
        (args.output / 'response.geojson').write_bytes(data)
    except (OSError, ValueError, KeyError) as error:
        result.update(status='failed', error_type=type(error).__name__, error=str(error))
        if isinstance(error, urllib.error.HTTPError):
            result['http_status'] = error.code
            result['service_message'] = error.read(4096).decode('utf-8', errors='replace')
    result['elapsed_seconds'] = round(time.monotonic() - start, 2)
    (args.output / 'result.json').write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps(result, ensure_ascii=False, indent=2), flush=True)


if __name__ == '__main__':
    main()
