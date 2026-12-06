#!/usr/bin/env python3
"""
Преобразует GTFS-фид Санкт-Петербурга в schedule.json для приложения «Расписание транспорта».

Источник (официальный фид портала общественного транспорта СПб, ключ не нужен):
  https://transport.orgp.spb.ru/Portal/transport/internalapi/gtfs/feed.zip

Примеры:
  # посмотреть список маршрутов в фиде
  python gtfs_to_schedule_fixed.py --feed feed.zip --list-routes

  # собрать расписание для выбранных маршрутов
  python gtfs_to_schedule_fixed.py --feed feed.zip --routes 1,22,100,3,40 -o schedule.json

  # собрать расписание по всем автобусным, трамвайным и троллейбусным маршрутам
  python gtfs_to_schedule_fixed.py --feed feed.zip --all-routes -o schedule.json

Только стандартная библиотека Python 3.8+.
"""
import argparse
import csv
import datetime as dt
import io
import itertools
import json
import ssl
import sys
import urllib.request
import zipfile
from collections import Counter, defaultdict

FEED_URL = "https://transport.orgp.spb.ru/Portal/transport/internalapi/gtfs/feed.zip"


# ---------------------------------------------------------------- чтение фида
def open_feed(path, insecure):
    if path:
        return zipfile.ZipFile(path)
    print(f"Скачиваю {FEED_URL} ...", file=sys.stderr)
    ctx = ssl.create_default_context()
    if insecure:
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
    try:
        with urllib.request.urlopen(FEED_URL, timeout=120, context=ctx) as resp:
            data = resp.read()
    except Exception as e:  # noqa: BLE001
        sys.exit(
            f"Не удалось скачать фид: {e}\n"
            "Варианты: добавьте --insecure (если ошибка сертификата), либо скачайте feed.zip\n"
            "в браузере и запустите скрипт с параметром --feed feed.zip"
        )
    return zipfile.ZipFile(io.BytesIO(data))


def read_csv(zf, name):
    """Итератор по строкам файла GTFS (dict, пробелы по краям убраны). Если файла нет — None."""
    if name not in zf.namelist():
        return None
    raw = zf.open(name)
    reader = csv.DictReader(io.TextIOWrapper(raw, encoding="utf-8-sig", newline=""))

    def gen():
        for row in reader:
            yield {(k or "").strip(): (v.strip() if isinstance(v, str) else "") for k, v in row.items()}

    return gen()


def parse_time(text):
    """'HH:MM:SS' (может быть >24 ч) -> секунды; пусто -> None."""
    text = (text or "").strip()
    if not text:
        return None
    try:
        h, m, *s = text.split(":")
        return int(h) * 3600 + int(m) * 60 + (int(s[0]) if s else 0)
    except ValueError:
        return None


def pretty(name, keep_case):
    name = " ".join((name or "").split())
    if keep_case:
        return name
    return " ".join(_cap(w) for w in name.lower().split(" "))


def _cap(word):
    """Первая буква слова — заглавная (кавычки и скобки в начале пропускаются)."""
    for i, ch in enumerate(word):
        if ch.isalpha():
            return word[:i] + ch.upper() + word[i + 1:]
    return word


def vehicle_type(row):
    t = (row.get("transport_type") or "").strip().lower()
    if t in ("bus",):
        return "BUS"
    if t in ("tram",):
        return "TRAM"
    if t in ("trolley", "trolleybus", "trolley_bus"):
        return "TROLLEY"
    rt = (row.get("route_type") or "").strip()
    return {"0": "TRAM", "3": "BUS", "11": "TROLLEY", "800": "TROLLEY"}.get(rt, "OTHER")


def active_services(zf, date, service_routes=None):
    """Множество service_id, действующих в указанную дату.

    Если календарь корректный, применяется стандартная логика GTFS.
    В некоторых версиях фида СПб end_date у всех строк ошибочно равен
    20191230, то есть оказывается раньше start_date. В таком случае
    расписания версионируются по route_id: для каждого маршрута и дня
    выбирается самая поздняя подходящая запись calendar.txt, дата начала
    которой не позже запрошенной даты.

    None возвращается только тогда, когда в архиве вообще нет календарных
    файлов: в этом случае расписание нельзя разделить по дням недели.
    """
    cal_iter = read_csv(zf, "calendar.txt")
    dates_iter = read_csv(zf, "calendar_dates.txt")
    if cal_iter is None and dates_iter is None:
        return None

    cal_rows = list(cal_iter or [])
    date_rows = list(dates_iter or [])
    ymd = date.strftime("%Y%m%d")
    weekday = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"][date.weekday()]

    # Исключения для конкретной даты: service_id -> exception_type.
    exceptions = {
        r.get("service_id", ""): r.get("exception_type", "")
        for r in date_rows if r.get("date") == ymd
    }

    # Обнаруживаем ошибочные интервалы (start_date позже end_date).
    invalid_ranges = any(
        r.get("start_date") and r.get("end_date")
        and r["start_date"] > r["end_date"]
        for r in cal_rows
    )

    if invalid_ranges:
        if service_routes is None:
            # Без связи service_id -> route_id нельзя безопасно определить,
            # какая версия расписания заменила предыдущую.
            return set()

        candidates_by_route = defaultdict(list)
        calendar_ids = set()
        for r in cal_rows:
            sid = r.get("service_id", "")
            calendar_ids.add(sid)
            start = r.get("start_date", "")
            if not sid or not start or start > ymd:
                continue

            runs_by_weekday = r.get(weekday, "").lower() in ("1", "true", "yes", "y")
            exception = exceptions.get(sid)

            # exception_type=1 может добавить рейс в нетипичный день.
            # exception_type=2 не делает нерабочий день рабочим, но для
            # обычного рабочего дня будет применён ниже как отмена.
            if not runs_by_weekday and exception != "1":
                continue

            for route_id in service_routes.get(sid, ()):
                candidates_by_route[route_id].append((start, sid, runs_by_weekday, exception))

        services = set()
        for candidates in candidates_by_route.values():
            latest_start = max(item[0] for item in candidates)
            for start, sid, runs_by_weekday, exception in candidates:
                if start != latest_start:
                    continue
                if exception == "2":
                    continue
                if runs_by_weekday or exception == "1":
                    services.add(sid)

        # calendar_dates-only service IDs (без строки в calendar.txt).
        for sid, exception in exceptions.items():
            if exception == "1" and sid not in calendar_ids:
                services.add(sid)
        return services

    # Стандартный GTFS-календарь с корректными start_date/end_date.
    services = set()
    for r in cal_rows:
        if (r.get(weekday, "").lower() in ("1", "true", "yes", "y")
                and r.get("start_date", "") <= ymd <= r.get("end_date", "99999999")):
            services.add(r["service_id"])

    for sid, exception in exceptions.items():
        if exception == "1":
            services.add(sid)
        elif exception == "2":
            services.discard(sid)
    return services


def calendar_range(zf):
    """(первая дата, последняя дата) действия календаря фида или None."""
    dates = []
    for r in read_csv(zf, "calendar.txt") or []:
        dates += [r.get("start_date", ""), r.get("end_date", "")]
    for r in read_csv(zf, "calendar_dates.txt") or []:
        dates.append(r.get("date", ""))
    parsed = []
    for d in dates:
        try:
            parsed.append(dt.datetime.strptime(d.strip(), "%Y%m%d").date())
        except ValueError:
            pass
    return (min(parsed), max(parsed)) if parsed else None


def diagnostics(zf, routes, base, service_routes=None):
    """Печатает сведения о календаре фида, чтобы понять, почему рейсы не сопоставились."""
    out = sys.stderr
    print("\n===== ДИАГНОСТИКА (пришлите этот блок разработчику) =====", file=out)
    for name in ("calendar.txt", "calendar_dates.txt", "trips.txt"):
        if name not in zf.namelist():
            print(f"{name}: ФАЙЛА НЕТ", file=out)
            continue
        with zf.open(name) as f:
            head = list(itertools.islice(io.TextIOWrapper(f, encoding="utf-8-sig"), 3))
        print(f"{name} (первые строки):", file=out)
        for line in head:
            print("   " + line.rstrip()[:200], file=out)
    calendar_rows = list(read_csv(zf, "calendar.txt") or [])
    invalid_ranges = sum(
        1 for r in calendar_rows
        if r.get("start_date") and r.get("end_date") and r["start_date"] > r["end_date"]
    )
    cal_ids = {r.get("service_id", "") for r in calendar_rows}
    cd_ids = {r.get("service_id", "") for r in (read_csv(zf, "calendar_dates.txt") or [])}
    print(f"  строк calendar.txt с start_date > end_date: {invalid_ranges}", file=out)
    trip_ids = {t.get("service_id", "") for t in read_csv(zf, "trips.txt") if t.get("route_id") in routes}
    print(f"service_id: в calendar.txt {len(cal_ids)}, в calendar_dates.txt {len(cd_ids)}, "
          f"у рейсов выбранных маршрутов {len(trip_ids)}", file=out)
    print(f"  совпадают с calendar.txt: {len(trip_ids & cal_ids)}, с calendar_dates.txt: {len(trip_ids & cd_ids)}", file=out)
    print(f"  примеры у рейсов: {sorted(trip_ids)[:5]}", file=out)
    print(f"  примеры в calendar.txt: {sorted(cal_ids)[:5]}", file=out)
    for k in range(7):
        d = base + dt.timedelta(days=k)
        sv = active_services(zf, d, service_routes)
        print(f"  {d}: действующих service_id — {'все' if sv is None else len(sv)}", file=out)
    print(f"период календаря: {calendar_range(zf)}", file=out)
    print("===== конец диагностики =====\n", file=out)


# ---------------------------------------------------------------- основная логика
def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--feed", help="путь к локальному feed.zip (иначе скачивается с портала)")
    ap.add_argument("--insecure", action="store_true", help="не проверять SSL-сертификат при скачивании")
    ap.add_argument("--routes", help="номера маршрутов через запятую, как на остановках: 1,22,100")
    ap.add_argument("--all-routes", action="store_true",
                    help="включить все маршруты выбранных типов (по умолчанию bus,tram,trolley)")
    ap.add_argument("--types", default="bus,tram,trolley", help="типы транспорта: bus,tram,trolley (по умолчанию все)")
    ap.add_argument("--date", help="начало недели YYYY-MM-DD: берутся 7 дат подряд, по одной на каждый день недели (по умолчанию сегодня)")
    ap.add_argument("--patterns", type=int, default=2,
                    help="сколько самых частых вариантов трассы брать на маршрут (по умолчанию 2: туда и обратно)")
    ap.add_argument("--keep-case", action="store_true", help="не менять регистр названий (в фиде они ЗАГЛАВНЫМИ)")
    ap.add_argument("--list-routes", action="store_true", help="вывести список маршрутов и выйти")
    ap.add_argument("-o", "--output", default="schedule.json")
    args = ap.parse_args()

    zf = open_feed(args.feed, args.insecure)
    types = {t.strip().upper() for t in args.types.split(",") if t.strip()}
    types = {"TROLLEY" if t == "TROLLEYBUS" else t for t in types}

    routes = {}
    for r in read_csv(zf, "routes.txt"):
        vt = vehicle_type(r)
        if vt in types:
            routes[r["route_id"]] = {
                "short": (r.get("route_short_name") or "").strip(),
                "long": (r.get("route_long_name") or "").strip(),
                "type": vt,
            }

    if args.list_routes:
        for rid, r in sorted(routes.items(), key=lambda x: (x[1]["type"], x[1]["short"])):
            print(f'{r["type"]:8} {r["short"]:8} {pretty(r["long"], args.keep_case)}')
        print(f"Всего маршрутов: {len(routes)}", file=sys.stderr)
        return

    if args.all_routes and args.routes:
        ap.error("Используйте либо --all-routes, либо --routes, но не оба параметра одновременно.")

    if args.all_routes:
        print(f"Выбраны все маршруты подходящих типов: {len(routes)} записей.", file=sys.stderr)
    else:
        if not args.routes:
            sys.exit("Укажите --routes 1,22,100 или --all-routes. Список маршрутов: --list-routes.")
        wanted = {x.strip().lower() for x in args.routes.split(",") if x.strip()}
        routes = {rid: r for rid, r in routes.items() if r["short"].lower() in wanted}
        found = {r["short"].lower() for r in routes.values()}
        for w in sorted(wanted - found):
            print(f"Предупреждение: маршрут «{w}» не найден", file=sys.stderr)
        if not routes:
            sys.exit("Подходящих маршрутов нет.")

    base = dt.date.fromisoformat(args.date) if args.date else dt.date.today()
    rng = calendar_range(zf)

    # В GTFS service_id обычно соответствует одной записи в calendar.txt.
    # Строим связь с route_id: она нужна для обработки испорченных дат фида СПб.
    service_routes = defaultdict(set)
    for t in read_csv(zf, "trips.txt"):
        if t["route_id"] in routes:
            service_routes[t.get("service_id", "")].add(t["route_id"])

    def collect(start):
        """Рейсы выбранных маршрутов и дни недели, в которые они выполняются."""
        week = {}
        for k in range(7):  # по одной дате на каждый день недели
            d = start + dt.timedelta(days=k)
            week[d.isoweekday()] = d
        day_services = {
            iso: active_services(zf, d, service_routes)
            for iso, d in week.items()
        }
        t_route, t_days, total = {}, {}, 0
        for t in read_csv(zf, "trips.txt"):
            if t["route_id"] in routes:
                total += 1
                days = {
                    iso for iso, sv in day_services.items()
                    if sv is None or t.get("service_id") in sv
                }
                if days:
                    t_route[t["trip_id"]] = t["route_id"]
                    t_days[t["trip_id"]] = days
        return week, t_route, t_days, total

    week, trip_route, trip_days, total_trips = collect(base)

    # Автосдвиг допустим только для корректного GTFS-календаря.
    # При ошибочных start_date/end_date диапазон в фиде не отражает срок действия.
    calendar_rows = list(read_csv(zf, "calendar.txt") or [])
    invalid_calendar_count = sum(
        1 for r in calendar_rows
        if r.get("start_date") and r.get("end_date") and r["start_date"] > r["end_date"]
    )
    invalid_calendar = invalid_calendar_count > 0
    if invalid_calendar:
        print(
            f"ВНИМАНИЕ: в calendar.txt обнаружено {invalid_calendar_count} строк "
            "с start_date позже end_date. Для них применяется выбор последней версии "
            "расписания по route_id и дате, а не режим «все рейсы ежедневно».",
            file=sys.stderr,
        )
    if not trip_route and rng and not invalid_calendar:
        lo, hi = rng
        shifted = max(lo, min(base, hi - dt.timedelta(days=6)))
        if shifted != base:
            print(f"На {base} рейсов нет; календарь фида действует с {lo} по {hi}. "
                  f"Использую неделю с {shifted}.", file=sys.stderr)
            base = shifted
            week, trip_route, trip_days, total_trips = collect(base)

    if not trip_route:
        diagnostics(zf, routes, base, service_routes)
        cal_services = sorted({r["service_id"] for r in calendar_rows})[:5]
        sample_trip_services = []
        for t in read_csv(zf, "trips.txt"):
            if t["route_id"] in routes and t.get("service_id") not in sample_trip_services:
                sample_trip_services.append(t.get("service_id"))
                if len(sample_trip_services) >= 5:
                    break
        sys.exit(
            "Не удалось определить действующие рейсы выбранных маршрутов на указанную неделю.\n"
            f"  найдено маршрутов: {len(routes)}, рейсов в trips.txt: {total_trips}\n"
            f"  период дат в календаре: {rng}\n"
            f"  service_id в calendar.txt: {cal_services}\n"
            f"  service_id у рейсов: {sample_trip_services}\n"
            "Скрипт не будет считать все рейсы ежедневными, чтобы не выдавать неверное расписание."
        )
    print("Даты по дням недели (1=Пн ... 7=Вс): "
          + ", ".join(f"{iso}={d}" for iso, d in sorted(week.items())), file=sys.stderr)

    # остановки рейсов (один проход по большому файлу)
    trip_stops = defaultdict(list)
    for st in read_csv(zf, "stop_times.txt"):
        tid = st["trip_id"]
        if tid in trip_route:
            secs = parse_time(st.get("departure_time")) or parse_time(st.get("arrival_time"))
            trip_stops[tid].append((int(st["stop_sequence"]), st["stop_id"], secs))

    freqs = defaultdict(list)
    fr = read_csv(zf, "frequencies.txt")
    if fr is not None:
        for r in fr:
            if r["trip_id"] in trip_route:
                s0, e0, h = parse_time(r["start_time"]), parse_time(r["end_time"]), int(r["headway_secs"])
                if s0 is not None and e0 is not None and h > 0:
                    freqs[r["trip_id"]].append((s0, e0, h))

    stop_names = {}
    for s in read_csv(zf, "stops.txt"):
        stop_names[s["stop_id"]] = pretty(s.get("stop_name"), args.keep_case)

    # группируем рейсы по варианту трассы (набор остановок по порядку)
    patterns = defaultdict(Counter)           # route_id -> Counter(pattern)
    trips_by_pattern = defaultdict(list)      # (route_id, pattern) -> [(trip_id, times)]
    for tid, items in trip_stops.items():
        items.sort()
        pat = tuple(sid for _, sid, _ in items)
        if len(pat) < 2:
            continue
        rid = trip_route[tid]
        patterns[rid][pat] += 1
        trips_by_pattern[(rid, pat)].append((tid, [secs for _, _, secs in items]))

    out_stops, out_routes, out_trips = {}, [], []
    stop_ids = {}           # gtfs stop_id -> новый int id

    def sid_of(gid):
        if gid not in stop_ids:
            stop_ids[gid] = len(stop_ids) + 1
        return stop_ids[gid]

    route_counter = 0
    for rid in sorted(patterns, key=lambda r: (routes[r]["short"].zfill(5))):
        info = routes[rid]
        for pat, _count in patterns[rid].most_common(max(1, args.patterns)):
            route_counter += 1
            first = stop_names.get(pat[0], pat[0])
            last = stop_names.get(pat[-1], pat[-1])
            out_routes.append({
                "id": route_counter,
                "number": info["short"],
                "type": info["type"],
                "name": f"{first} — {last}",
                "stopIds": [sid_of(g) for g in pat],
            })
            for i, g in enumerate(pat):
                nid = sid_of(g)
                if nid not in out_stops:
                    out_stops[nid] = {
                        "id": nid,
                        "name": stop_names.get(g, g),
                        "district": ("→ " + stop_names.get(pat[i + 1], pat[i + 1])) if i + 1 < len(pat) else "конечная",
                    }
            # времена по остановкам и дням недели: остановка -> день -> {минуты}
            times = defaultdict(lambda: defaultdict(set))
            for tid, secs_list in trips_by_pattern[(rid, pat)]:
                secs_list = interpolate(secs_list)
                base_s = next((x for x in secs_list if x is not None), None)
                if base_s is None:
                    continue
                for iso in trip_days[tid]:
                    if tid in freqs:
                        for start, end, step in freqs[tid]:
                            for t0 in range(start, end, step):
                                for g, x in zip(pat, secs_list):
                                    if x is not None:
                                        times[g][iso].add((t0 + x - base_s) // 60 % 1440)
                    else:
                        for g, x in zip(pat, secs_list):
                            if x is not None:
                                times[g][iso].add(x // 60 % 1440)
            for g in pat:
                if g not in times:
                    continue
                # дни с одинаковым расписанием объединяем в одну запись
                groups = defaultdict(list)
                for iso, ms in times[g].items():
                    groups[tuple(sorted(ms))].append(iso)
                for ms, days in sorted(groups.items(), key=lambda kv: min(kv[1])):
                    out_trips.append({
                        "routeId": route_counter,
                        "stopId": sid_of(g),
                        "days": sorted(days),
                        "times": [f"{m // 60:02d}:{m % 60:02d}" for m in ms],
                    })

    result = {
        "stops": [out_stops[k] for k in sorted(out_stops)],
        "routes": out_routes,
        "trips": out_trips,
    }
    with open(args.output, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, separators=(",", ":"))
    size = len(json.dumps(result, ensure_ascii=False).encode("utf-8")) / 1024 / 1024
    print(f"Готово: {args.output} — остановок {len(result['stops'])}, "
          f"маршрутов (с учётом направлений) {len(out_routes)}, записей расписания {len(out_trips)}, "
          f"размер {size:.1f} МБ", file=sys.stderr)
    if size > 8:
        print("Файл большой: уменьшите число маршрутов в --routes.", file=sys.stderr)


def interpolate(secs_list):
    """Заполняет пропущенные времена между известными линейно."""
    res = list(secs_list)
    known = [i for i, s in enumerate(res) if s is not None]
    for a, b in zip(known, known[1:]):
        for i in range(a + 1, b):
            res[i] = res[a] + (res[b] - res[a]) * (i - a) // (b - a)
    return res


if __name__ == "__main__":
    main()
