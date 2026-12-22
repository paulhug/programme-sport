#!/usr/bin/env python3
"""Synthetic fixture contribution only. No Health Connect/device/network access."""
import argparse
from datetime import datetime, timedelta, timezone
from decimal import Decimal, localcontext
import json
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

INTERVALS = 365 * 24 * 12
WEIGHTS = 53
TYPE_COUNT = 5
UTC = timezone.utc
TYPES = ("StepsRecord", "DistanceRecord", "ActiveCaloriesBurnedRecord", "TotalCaloriesBurnedRecord")

def expected_totals(end_epoch, zone_name, mode):
    if mode not in ("pilot", "year") or end_epoch <= 365 * 86400 or end_epoch % 300:
        raise ValueError("ARGUMENTS_INVALIDES")
    zone = ZoneInfo(zone_name)
    end = datetime.fromtimestamp(end_epoch, UTC)
    begin = end - timedelta(days=365)
    count = 4 * 288 if mode == "pilot" else INTERVALS
    days = {}
    def row(day):
        name = day.isoformat()
        if name not in days:
            start = datetime.combine(day, datetime.min.time(), zone)
            until = datetime.combine(day + timedelta(days=1), datetime.min.time(), zone)
            days[name] = {"day": name, "calendar_day_seconds": int((until.astimezone(UTC)-start.astimezone(UTC)).total_seconds()),
                          "covered_seconds": 0, "intervals_starting_on_day": 0,
                          "sums": {kind: Decimal(0) for kind in TYPES}}
        return days[name]
    for index in range(count):
        # Chronological index from the immutable 365-day anchor: existing values are unchanged.
        slot = INTERVALS - 1 - index
        start = begin + timedelta(seconds=slot * 300)
        finish = start + timedelta(seconds=300)
        local = start.astimezone(zone)
        steps = 15 + slot % 35 if 7 <= local.hour < 23 else 0
        amounts = (Decimal(steps), Decimal(steps)*Decimal("0.72"), Decimal(steps)*Decimal("0.045"),
                   Decimal(steps)*Decimal("0.045")+Decimal("5.2"))
        row(local.date())["intervals_starting_on_day"] += 1
        # Split at real local dates, preserving DST 23/25h days and partial current day.
        cursor = start
        while cursor < finish:
            day = cursor.astimezone(zone).date()
            midnight = datetime.combine(day + timedelta(days=1), datetime.min.time(), zone).astimezone(UTC)
            boundary = min(finish, midnight)
            if boundary <= cursor:
                raise ValueError("FRONTIERE_CALENDRIER_INVALIDE")
            seconds = int((boundary-cursor).total_seconds())
            target = row(day)
            target["covered_seconds"] += seconds
            with localcontext() as ctx:
                ctx.prec = 40
                for kind, amount in zip(TYPES, amounts):
                    target["sums"][kind] += amount*Decimal(seconds)/Decimal(300)
            cursor = boundary
    today = end.astimezone(zone).date()
    references = [(today - timedelta(days=offset)).isoformat() for offset in range(4)]
    for offset in range(4):
        row(today - timedelta(days=offset))
    output = []
    for name in sorted(days):
        item = days[name]
        sums = item.pop("sums")
        item["fixture_records_present"] = item["covered_seconds"] > 0
        item["dst_day"] = item["calendar_day_seconds"] != 86400
        item["reference_current_or_three_past"] = name in references
        item["values"] = {kind: {"value": format(sums[kind], "f"),
            "unit": "count" if kind == "StepsRecord" else "m" if kind == "DistanceRecord" else "kcal"} for kind in TYPES}
        output.append(item)
    return {"label": "SYNTHETIC_FIXTURE_CONTRIBUTION_NOT_GLOBAL_HEALTH_CONNECT_TOTAL",
            "warning_fr": "Contribution de cet outil uniquement ; les autres origines peuvent modifier les totaux globaux. Aucune comparaison Samsung Health attestée. Une journée sans enregistrement ne prouve pas un agrégat HC égal à zéro.",
            "dataset_version": 1, "checkpoint_schema": 3, "mode": mode, "end_epoch": end_epoch,
            "zone": zone_name, "end_utc": end.isoformat(), "immutable_dataset_begin_utc": begin.isoformat(),
            "expected_records": WEIGHTS + count*TYPE_COUNT, "weekly_weight_records": WEIGHTS,
            "intervals_per_type": count, "heart_rate_samples": count*5,
            "reference_days": references, "required_relative_error_max": "0.005", "days": output}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--end-epoch", required=True, type=int, help="Exact immutable epoch displayed by the fixture UI")
    parser.add_argument("--zone", required=True, help="Exact saved IANA zone displayed by the fixture UI")
    parser.add_argument("--mode", choices=("pilot", "year"), required=True)
    args = parser.parse_args()
    try:
        result = expected_totals(args.end_epoch, args.zone, args.mode)
    except ZoneInfoNotFoundError:
        parser.exit(2, "ZONE_IANA_INDISPONIBLE : base de fuseaux système nécessaire ; aucune installation automatique.\n")
    except (ValueError, OverflowError, OSError):
        parser.exit(2, "ARGUMENTS_OU_CALENDRIER_INVALIDES\n")
    print(json.dumps(result, ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
