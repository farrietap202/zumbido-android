#!/usr/bin/env python3
"""
Automated collector for Zumbido's live multi-platform Spanish viral feed (v7).
Focus: Humor, Comedia, Trends, Memes, Fails, Bromas & Curiosidades (no music/sports/ads).
Sources:
  - TikTok: TikWM regional trending feed for every country in COUNTRIES (includes Costa Rica)
  - Instagram Reels: reels embedded in per-country entertainment RSS feeds + OpenGraph stats/covers
  - Facebook Watch: public Hispanic humor/comedy/trends pages
  - YouTube: InnerTube search, one localized query set per country

Every video is tagged with the country it was collected for, so the app can put a user's own
country first. Numbers a network does not publish are estimated and flagged as such
(viewsEstimated / engagementEstimated); they are never presented as real.
"""
import html
import json
import math
import re
import time
import unicodedata
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
from pathlib import Path

MOBILE_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"


def http_get(url: str, headers: dict, timeout: int = 10) -> str | None:
    try:
        req = urllib.request.Request(url, headers=headers)
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return resp.read().decode("utf-8", errors="ignore")
    except Exception:
        return None


def http_post_json(url: str, payload: dict, headers: dict, timeout: int = 10) -> dict | None:
    try:
        body = json.dumps(payload).encode("utf-8")
        hdrs = dict(headers)
        hdrs["Content-Type"] = "application/json; charset=utf-8"
        req = urllib.request.Request(url, data=body, headers=hdrs, method="POST")
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", errors="ignore")
            return json.loads(raw)
    except Exception:
        return None


# Smaller countries go first: a video trending in several countries keeps the first tag it gets,
# and big markets have plenty of videos of their own.
COUNTRIES = {
    "CR": "costa rica",
    "PE": "peru",
    "CL": "chile",
    "CO": "colombia",
    "AR": "argentina",
    "ES": "españa",
    "MX": "mexico",
}
HISPANIC_CREATOR_REGIONS = {
    "MX", "ES", "AR", "CO", "CL", "PE", "CR", "VE", "EC", "GT", "HN", "SV",
    "NI", "PA", "DO", "PR", "CU", "BO", "PY", "UY", "GQ",
}
SPANISH_HINTS = {
    "el", "los", "las", "una", "que", "con", "para", "por", "cuando", "como", "pero", "esto",
    "este", "esta", "mi", "tu", "su", "del", "muy", "asi", "porque", "quien", "donde", "parati",
    "humor", "risa", "espanol", "comedia", "es", "en", "y",
}


def looks_spanish(text: str) -> bool:
    if re.search(r"[ñ¿¡]", text.lower()):
        return True
    return len(set(normalize(text).split()) & SPANISH_HINTS) >= 2


def media_expiry(url: str) -> int | None:
    """Unix time at which a signed CDN url stops working, or None if it is not a signed url."""
    m = re.search(r"[?&]oe=([0-9A-Fa-f]{8})(?:&|$)", url)
    if m:
        return int(m.group(1), 16)
    m = re.search(r"[?&]x-expires=(\d{10})", url)
    return int(m.group(1)) if m else None


def is_expired(url: str, margin: int = 3600) -> bool:
    exp = media_expiry(url)
    return exp is not None and exp <= time.time() + margin


IG_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"


def instagram_published_ms(code: str) -> int:
    """Instagram media ids embed their creation time (ms since 2011-08-24)."""
    media_id = 0
    for ch in code[:11]:
        media_id = media_id * 64 + IG_ALPHABET.index(ch)
    return (media_id >> 23) + 1_314_220_021_721


def tiktok_published_ms(video_id: str) -> int:
    """TikTok ids are snowflakes: the high 32 bits are the creation time in seconds."""
    return (int(video_id) >> 32) * 1000


RELATIVE_UNITS = (
    ("segundo", 1), ("minuto", 60), ("hora", 3600), ("día", 86400), ("dia", 86400),
    ("semana", 604800), ("mes", 2_629_800), ("año", 31_557_600),
)


def relative_published_ms(label: str) -> int:
    m = re.search(r"(\d+)\s+(\w+)", label.lower())
    if not m:
        return 0
    for unit, secs in RELATIVE_UNITS:
        if m.group(2).startswith(unit):
            return int((time.time() - int(m.group(1)) * secs) * 1000)
    return 0


def normalize(text: str) -> str:
    nfd = unicodedata.normalize("NFD", text.lower())
    stripped = "".join(c for c in nfd if unicodedata.category(c) != "Mn")
    return " " + re.sub(r"[^a-z0-9\s]", " ", stripped) + " "


def extract_hashtags(text: str, limit: int = 8) -> list[str]:
    if not text:
        return []
    seen = set()
    out = []
    for raw in re.findall(r"#([A-Za-zÀ-ÿ0-9_]{2,28})", text):
        slug = re.sub(r"[^a-z0-9_]", "", "".join(
            c for c in unicodedata.normalize("NFD", raw.lower())
            if unicodedata.category(c) != "Mn"
        ))
        if len(slug) < 2 or slug.isdigit() or slug in ("ad", "ads", "sponsored", "publicidad"):
            continue
        if slug not in seen:
            seen.add(slug)
            out.append(raw)
        if len(out) >= limit:
            break
    return out


BLOCKED_TERMS = {
    "official video", "video oficial", "music video", "videoclip", "lyric video",
    "official audio", "audio oficial", "bzrp", "music sessions", "vevo",
    "reggaeton", "cancion", "cancion oficial", "album completo", "concierto en vivo",
    "fullsong", "lovesong", "songedit", "viralsong", "treandingsong", "lyrics",
    "karol g", "shakira", "bad bunny", "luis fonsi", "daddy yankee",
    "peso pluma", "feid", "quevedo", "maluma", "j balvin", "rauw alejandro",
    "bizarrap", "corrido tumbado", "corridos tumbados", "cumbia mix",
    "salsa mix", "bachata", "estreno musical", "video musical", "single oficial",
    "spotify", "billboard", "grammy", "latin grammy",
    "futbol", "goles", "golazo", "real madrid", "fc barcelona", "barcelona",
    "laliga", "la liga", "champions", "champions league", "espn", "chiringuito",
    "messi", "cristiano", "cristiano ronaldo", "mbappe", "vinicius", "neymar",
    "nba", "boxeo", "ufc", "formula 1", "f1", "partido completo", "resumen partido",
    "penal", "penalti", "deporte", "deportes", "acmilan", "ac milan", "calcio",
    "serie a", "premier league", "liga mx", "ligamx", "chivas", "chivasdelguadalajara",
    "cruz azul", "copa america", "mundial", "tenis", "beisbol", "nfl", "fifa",
    "libertadores", "boca juniors", "river plate", "el clasico", "fichajes",
    "saprissa", "deportivo saprissa", "alajuelense", "liga deportiva alajuelense",
    "herediano", "cartagines", "fedefut", "la sele",
    "turbotax", "quickbooks", "intuit", "dominos",
}

AD_TAG_RE = re.compile(r"(^|\s)#(?:ad|sponsored|publicidad)(\s|$)", re.IGNORECASE)


def is_blocked(title: str, author: str = "", tags: list[str] | None = None, category: str = "") -> bool:
    if category in ("MUSIC_DANCE", "SPORTS"):
        return True
    raw = f"{title} {author} {' '.join(tags or [])}"
    if AD_TAG_RE.search(raw):
        return True
    t = normalize(raw)
    return any(f" {w} " in t for w in BLOCKED_TERMS)


def classify_category(title: str, author: str = "", default_cat: str = "HUMOR", is_short: bool = False) -> str:
    t = normalize(f"{title} {author}")
    def has_any(*words: str) -> bool:
        return any(f" {w} " in t for w in words)

    if has_any("fail", "fails", "caida", "caidas", "broma", "bromas", "prank", "susto", "blooper", "bloopers"):
        return "FAILS_PRANKS"
    if has_any("sketch", "sketches", "standup", "stand up", "comedia", "comediante", "parodia", "enchufetv", "backdoor", "werevertumorro", "cotorrisa", "chumel", "pulso", "hormiguero"):
        return "COMEDY"
    if has_any("humor", "meme", "memes", "risa", "gracioso", "chiste", "chistes", "funny", "funnyreels", "deforma", "memelas", "jaja"):
        return "HUMOR"
    if has_any("trend", "trends", "reto", "retos", "challenge", "pov", "parati", "fyp", "viral", "virales", "tendencia", "coreanovlogs"):
        return "TRENDS"
    if has_any("minecraft", "fortnite", "gta", "valorant", "free fire", "roblox", "gameplay", "rubius", "auron", "ibai", "gaming", "stream", "twitch", "gamer"):
        return "GAMING"
    if has_any("receta", "cocina", "comida", "tacos", "asado", "viaje", "luisito", "chef", "postre", "restaurante", "pizza", "kiwilimon", "garnacha"):
        return "FOOD_TRAVEL"
    if has_any("iphone", "android", "samsung", "xiaomi", "tecnologia", "inteligencia artificial", "review", "unboxing", "celular", "truco", "trucos", "ia"):
        return "TECH"
    if has_any("podcast", "entrevista", "reaccion", "chisme", "storytime", "untalfredo", "yordi", "telemundo", "badabun", "venga"):
        return "PODCAST_REACTIONS"
    if has_any("curiosidades", "sabias que", "misterio", "ciencia", "experimento", "top 10", "increible", "historia", "datos", "psicologia", "playground", "pictoline", "sopitas"):
        return "CURIOSITIES"
    return "SHORTS_REELS" if is_short else default_cat


def viral_score(views: int, likes: int, comments: int) -> int:
    sv = max(1.0, float(views))
    vf = min(1.0, max(0.25, math.log(sv) / math.log(50_000_000.0)))
    er = min(0.25, max(0.0, (likes + comments * 4.0) / sv))
    ef = min(1.0, max(0.2, er / 0.10))
    return int(min(99, max(65, round(vf * 65.0 + ef * 34.0))))


def parse_compact_count(raw: str | None) -> int:
    if not raw:
        return 0
    s = raw.strip().upper().replace(",", "")
    mult = 1.0
    if s.endswith("B"):
        mult, s = 1_000_000_000.0, s[:-1]
    elif s.endswith("M"):
        mult, s = 1_000_000.0, s[:-1]
    elif s.endswith("K"):
        mult, s = 1_000.0, s[:-1]
    try:
        return int(float(s) * mult)
    except Exception:
        return 0


TIKTOK_MIN_VIEWS = 10_000


def collect_tiktok(seen: set) -> list[dict]:
    out = []
    # Costa Rica gets a second pass: its feed repeats less and it is the smallest catalogue.
    for region in (*COUNTRIES, "CR"):
        raw = http_get(
            f"https://www.tikwm.com/api/feed/list?region={region}&count=30",
            {"User-Agent": MOBILE_UA, "Accept": "application/json"},
            timeout=9,
        )
        if raw and raw.lstrip().startswith("{"):
            try:
                data = json.loads(raw)
                print(f"[tiktok:{region}] code={data.get('code')} items={len(data.get('data') or [])} {data.get('msg', '')}")
                if data.get("code") == 0:
                    for item in data.get("data") or []:
                        vid = str(item.get("video_id") or item.get("id") or "").strip()
                        if not vid.isdigit() or f"tt_{vid}" in seen:
                            continue
                        author = item.get("author") or {}
                        nick = (author.get("nickname") or "Creador TikTok").strip()
                        uid = (author.get("unique_id") or "tiktok").strip()
                        title = (item.get("title") or "").strip() or f"Video viral de {nick} en TikTok"
                        cover = (item.get("cover") or item.get("origin_cover") or "").strip()
                        if not cover or item.get("is_ad"):
                            continue
                        if item.get("region") not in HISPANIC_CREATOR_REGIONS and not looks_spanish(title):
                            continue
                        hashtags = extract_hashtags(title, limit=8)
                        cat = classify_category(title, nick, default_cat="HUMOR", is_short=True)
                        if is_blocked(title, f"{nick} {uid}", hashtags, cat):
                            continue
                        views = int(item.get("play_count") or 0)
                        if views < TIKTOK_MIN_VIEWS:  # promoted posts slip into the feed with a handful of views
                            continue
                        seen.add(f"tt_{vid}")
                        likes = int(item.get("digg_count") or 0)
                        comments = int(item.get("comment_count") or 0)
                        shares = int(item.get("share_count") or 0)
                        duration = int(item.get("duration") or 0)
                        web_url = f"https://www.tiktok.com/@{uid}/video/{vid}"
                        out.append({
                            "id": f"tt_{vid}",
                            "title": title[:130],
                            "description": f"Tendencia real en TikTok ({region}) · @{uid}",
                            "creatorName": nick,
                            "creatorHandle": f"@{uid}",
                            "platform": "TIKTOK",
                            "category": cat,
                            "region": region,
                            "thumbnailUrl": cover,
                            "videoUrl": web_url,
                            "directStreamUrl": None,
                            "embedUrl": f"https://www.tiktok.com/player/v1/{vid}?autoplay=1&music_info=1&description=1",
                            "playbackSource": "TIKTOK_EMBED",
                            "views": views,
                            "likes": likes,
                            "comments": comments,
                            "shares": shares,
                            "durationSeconds": duration,
                            "publishedLabel": f"Tendencia · TikTok {region}",
                            "publishedAtMs": tiktok_published_ms(vid),
                            "tags": list(dict.fromkeys(hashtags + ["TikTok", region, nick, "Viral"])),
                            "isVertical": True,
                            "viralScore": viral_score(views, likes, comments),
                        })
            except Exception as err:
                print(f"[tiktok:{region}] {err!r}")
        time.sleep(1.5)
    return out


INSTAGRAM_FEEDS = [
    ("CR", "https://www.nacion.com/arc/outboundfeeds/rss/category/viva/?outputType=xml"),
    ("CR", "https://www.nacion.com/arc/outboundfeeds/rss/?outputType=xml"),
    ("MX", "https://los40.com.mx/arc/outboundfeeds/rss/?outputType=xml"),
    ("ES", "https://los40.com/arc/outboundfeeds/rss/?outputType=xml"),
    ("CO", "https://los40.com.co/arc/outboundfeeds/rss/?outputType=xml"),
    ("AR", "https://los40.com.ar/arc/outboundfeeds/rss/?outputType=xml"),
    ("CL", "https://los40.cl/arc/outboundfeeds/rss/?outputType=xml"),
]
INSTAGRAM_MAX_AGE_MS = 120 * 86_400_000


def interleave(groups: list[list]) -> list:
    out = []
    for i in range(max((len(g) for g in groups), default=0)):
        out.extend(g[i] for g in groups if i < len(g))
    return out


def fetch_instagram_reel(code: str, region: str) -> dict | None:
    page = http_get(
        f"https://www.instagram.com/reel/{code}/",
        {"User-Agent": "curl/8.4.0", "Accept-Language": "es-ES,es;q=0.9"},
        timeout=7,
    )
    if not page:
        return None
    desc_m = re.search(r'property="og:description"\s+content="([^"]+)"', page)
    img_m = re.search(r'property="og:image"\s+content="([^"]+)"', page)
    if not desc_m or not img_m:
        return None
    desc = html.unescape(desc_m.group(1))
    img = html.unescape(img_m.group(1)).strip()
    if not img:
        return None
    # "1,424 likes, 10 comments - handle el December 28, 2026: ..." ("on" when served in English)
    handle_m = re.search(r"(?:^|-\s+)([A-Za-z0-9._]+)\s+(?:on|el)\s+[A-Z]", desc)
    handle = handle_m.group(1) if handle_m else "instagram"
    cap_m = re.search(r':\s*"(.*)"\s*\.?\s*$', desc, re.S)
    title = re.sub(r"\s+", " ", cap_m.group(1)).strip() if cap_m else ""
    title = title or f"Reel de @{handle} en Instagram"
    hashtags = extract_hashtags(f"{title} {desc}", limit=8)
    cat = classify_category(title, handle, default_cat="HUMOR", is_short=True)
    if is_blocked(title, handle, hashtags, cat):
        return None
    likes_m = re.search(r"([\d.,]+\s*[KMBkmb]?)\s+likes?", desc, re.I)
    comm_m = re.search(r"([\d.,]+\s*[KMBkmb]?)\s+comments?", desc, re.I)
    likes = parse_compact_count(likes_m.group(1) if likes_m else None)
    comments = parse_compact_count(comm_m.group(1) if comm_m else None)
    views = likes * 11
    return {
        "id": f"ig_{code}",
        "title": title[:130],
        "description": f"Reel de @{handle} en Instagram",
        "creatorName": handle,
        "creatorHandle": f"@{handle}",
        "platform": "INSTAGRAM",
        "category": cat,
        "region": region,
        "thumbnailUrl": img,
        "videoUrl": f"https://www.instagram.com/reel/{code}/",
        "directStreamUrl": None,
        "embedUrl": f"https://www.instagram.com/reel/{code}/embed/",
        "playbackSource": "INSTAGRAM_EMBED",
        "views": views,
        "likes": likes,
        "comments": comments,
        "shares": 0,
        "viewsEstimated": True,
        "durationSeconds": 0,
        "publishedLabel": "Tendencia · Instagram",
        "publishedAtMs": instagram_published_ms(code),
        "tags": list(dict.fromkeys(hashtags + ["Instagram", "Reels", handle])),
        "isVertical": True,
        "viralScore": viral_score(views, likes, comments),
    }


def collect_instagram(seen: set) -> list[dict]:
    def codes_from(feed: tuple[str, str]) -> list[tuple[str, str]]:
        region, url = feed
        xml = http_get(url, {"User-Agent": DESKTOP_UA}, timeout=12) or ""
        found = dict.fromkeys(re.findall(r"instagram\.com/(?:[^/\"'\s<>]+/)?reel/([A-Za-z0-9_-]{8,15})", xml))
        oldest = time.time() * 1000 - INSTAGRAM_MAX_AGE_MS
        return [(c, region) for c in found if instagram_published_ms(c) >= oldest]

    with ThreadPoolExecutor(max_workers=6) as pool:
        by_code: dict[str, str] = {}
        for code, region in interleave(list(pool.map(codes_from, INSTAGRAM_FEEDS))):
            by_code.setdefault(code, region)
        reels = pool.map(lambda item: fetch_instagram_reel(*item), list(by_code.items())[:64])
        out = [r for r in reels if r and r["id"] not in seen]
    seen.update(r["id"] for r in out)
    return out


def collect_facebook(seen: set) -> list[dict]:
    headers = {
        "User-Agent": DESKTOP_UA,
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "es-ES,es;q=0.9",
        "Sec-Fetch-Mode": "navigate",
        "Sec-Fetch-Site": "none",
        "Sec-Fetch-Dest": "document",
    }
    pages = [
        ("ElDeforma", "El Deforma", "MX", "HUMOR"),
        ("enchufetv", "enchufetv", "ALL_HISPANIC", "COMEDY"),
        ("BackdoorHumor", "Backdoor Humor", "MX", "COMEDY"),
        ("LaCotorrisa", "La Cotorrisa", "MX", "COMEDY"),
        ("memelasdeorizaba", "Memelas de Orizaba", "MX", "HUMOR"),
        ("Werevertumorro", "Werevertumorro", "MX", "COMEDY"),
        ("UnTalFredo", "UnTalFredo", "MX", "PODCAST_REACTIONS"),
        ("ElHormiguero", "El Hormiguero", "ES", "COMEDY"),
        ("ChumelTorres", "Chumel Torres", "MX", "COMEDY"),
        ("ElPulsoDeLaRepublica", "El Pulso de la República", "MX", "COMEDY"),
        ("YordiRosado", "Yordi Rosado", "MX", "PODCAST_REACTIONS"),
        ("CoreanoVlogs", "Coreano Vlogs", "MX", "TRENDS"),
        ("LaRutaDeLaGarnacha", "La Ruta de la Garnacha", "MX", "FOOD_TRAVEL"),
        ("LuisitoComunica", "Luisito Comunica", "MX", "FOOD_TRAVEL"),
        ("kiwilimon", "Kiwilimón", "MX", "FOOD_TRAVEL"),
        ("Pictoline", "Pictoline", "ALL_HISPANIC", "CURIOSITIES"),
        ("Sopitas", "Sopitas", "MX", "CURIOSITIES"),
        ("PlayGroundMag", "PlayGround", "ES", "CURIOSITIES"),
        ("BadabunOficial", "Badabun", "MX", "TRENDS"),
        ("VengaLaAlegria", "Venga La Alegría", "MX", "HUMOR"),
        ("DespiertaAmerica", "Despierta América", "ALL_HISPANIC", "PODCAST_REACTIONS"),
        ("Telemundo", "Telemundo", "ALL_HISPANIC", "PODCAST_REACTIONS"),
        ("mediadocenaoficial", "La Media Docena", "CR", "COMEDY"),
        ("PelandoElOjo", "Pelando el Ojo", "CR", "COMEDY"),
        ("elchineadazocr", "El Chineadazo", "CR", "COMEDY"),
        ("CostaRicaMemes", "Memes Costa Rica", "CR", "HUMOR"),
        ("ticosmemes", "Ticos Memes", "CR", "HUMOR"),
        ("soloencostarica", "Solo en Costa Rica", "CR", "TRENDS"),
        ("exafmcostarica", "Exa FM Costa Rica", "CR", "TRENDS"),
        ("ElChinamo", "El Chinamo", "CR", "HUMOR"),
        ("QueBuenaTardeCR", "Teletica Entretenimiento", "CR", "PODCAST_REACTIONS"),
        ("debocaenbocacr", "De Boca en Boca CR", "CR", "PODCAST_REACTIONS"),
        ("BuenDiaCR", "Buen Día", "CR", "FOOD_TRAVEL"),
    ]
    by_page: list[list[dict]] = []
    with ThreadPoolExecutor(max_workers=4) as pool:
        htmls = list(pool.map(lambda p: http_get(f"https://www.facebook.com/{p[0]}/videos", headers, timeout=12), pages))
    for (slug, name, region, default_cat), page in zip(pages, htmls):
        if not page:
            continue
        out: list[dict] = []
        by_page.append(out)
        for m in re.finditer(r'"playable_url(?:_quality_hd)?":"(https?:\\?/\\?/[^"]+)"', page):
            if len(out) >= 8:
                break
            win = page[max(0, m.start() - 1600): min(len(page), m.end() + 1800)]
            vid_m = (
                re.search(r'"__typename":"Video","id":"(\d{10,20})"', win)
                or re.search(r'"video_id":"(\d{10,20})"', win)
                or re.search(r'/videos/(?:[^/"\s]+/)?(\d{10,20})', win)
            )
            if not vid_m:
                continue
            vid = vid_m.group(1)
            if f"fb_{vid}" in seen:
                continue
            thumb_m = re.search(r'"preferred_thumbnail":\{"image":\{"uri":"(https?:\\?/\\?/[^"]+)"', win)
            thumb = thumb_m.group(1).replace("\\/", "/").strip() if thumb_m else ""
            if not thumb:
                continue
            title_m = re.search(r'"video_title":\{"text":"((?:[^"\\]|\\.)+)"', win) or re.search(
                r'"message":\{"text":"((?:[^"\\]|\\.)+)"', win
            )
            title = f"Video viral de {name} en Facebook"
            if title_m:
                try:
                    title = json.loads(f'"{title_m.group(1)}"')
                except Exception:
                    title = title_m.group(1)
            title = re.sub(r"\s+", " ", title).strip() or f"Video viral de {name} en Facebook"
            hashtags = extract_hashtags(title, limit=8)
            cat = classify_category(title, name, default_cat=default_cat, is_short=False)
            if is_blocked(title, name, hashtags, cat):
                continue
            views_m = re.search(r'"(?:play_count|video_view_count)":(\d+)', win)
            views = int(views_m.group(1)) if views_m else 0
            likes_m = re.search(r'"reaction_count":(?:\{"count":)?(\d+)', win)
            likes = int(likes_m.group(1)) if likes_m else int(views * 0.045)
            comments = int(likes * 0.08)
            published_m = re.search(r'"publish_time":(\d{10})', win)
            duration_m = re.search(r'"playable_duration_in_ms":(\d+)', win)
            web_url = f"https://www.facebook.com/{slug}/videos/{vid}/"
            embed_url = f"https://www.facebook.com/plugins/video.php?href={urllib.parse.quote(web_url, safe='')}&show_text=false&autoplay=true&t=0"
            seen.add(f"fb_{vid}")
            out.append({
                "id": f"fb_{vid}",
                "title": title[:130],
                "description": f"Video oficial de {name} en Facebook Watch",
                "creatorName": name,
                "creatorHandle": f"@{slug}",
                "platform": "FACEBOOK",
                "category": cat,
                "region": region,
                "thumbnailUrl": thumb,
                "videoUrl": web_url,
                "directStreamUrl": None,
                "embedUrl": embed_url,
                "playbackSource": "FACEBOOK_EMBED",
                "views": views,
                "likes": likes,
                "comments": comments,
                "shares": 0,
                "engagementEstimated": True,
                "durationSeconds": int(duration_m.group(1)) // 1000 if duration_m else 0,
                "publishedLabel": "Tendencia · Facebook",
                "publishedAtMs": int(published_m.group(1)) * 1000 if published_m else 0,
                "tags": list(dict.fromkeys(hashtags + ["Facebook", name, region])),
                "isVertical": False,
                "viralScore": viral_score(views, likes, comments),
            })
    return interleave(by_page)


def _read_yt_text(obj: dict | None) -> str:
    if not isinstance(obj, dict):
        return ""
    if obj.get("simpleText"):
        return str(obj["simpleText"])
    return "".join(str(r.get("text", "")) for r in (obj.get("runs") or []) if isinstance(r, dict))


def collect_youtube(seen: set) -> list[dict]:
    # A video is only tagged with a country when the query itself was about that country.
    queries = [
        ("sketches comedia stand up chistes risa español", "ALL_HISPANIC"),
        ("fails caidas bromas pesadas pranks español", "ALL_HISPANIC"),
        ("animales graciosos gatos perros viral español", "ALL_HISPANIC"),
        ("humor tico costa rica", "CR"),
        ("cosas que pasan en costa rica viral", "CR"),
        ("media docena humor tico", "CR"),
    ] + [(f"humor comedia viral {hint}", code) for code, hint in COUNTRIES.items() if code != "CR"]
    headers = {
        "User-Agent": DESKTOP_UA,
        "Accept-Language": "es-419,es;q=0.9",
        "Origin": "https://www.youtube.com",
        "Referer": "https://www.youtube.com/",
    }
    out = []
    for query, region in queries:
        payload = {
            "context": {
                "client": {
                    "clientName": "WEB",
                    "clientVersion": "2.20250201.01.00",
                    "hl": "es",
                    "gl": "MX" if region == "ALL_HISPANIC" else region,
                    "utcOffsetMinutes": -360,
                }
            },
            "query": query,
        }
        data = http_post_json("https://www.youtube.com/youtubei/v1/search?prettyPrint=false", payload, headers, timeout=10)
        if not data:
            continue

        found_renderers = []
        def walk(node):
            if len(found_renderers) >= 16:
                return
            if isinstance(node, dict):
                if "videoRenderer" in node and isinstance(node["videoRenderer"], dict):
                    found_renderers.append(node["videoRenderer"])
                    return
                for v in node.values():
                    walk(v)
            elif isinstance(node, list):
                for item in node:
                    walk(item)

        walk(data)
        for vr in found_renderers:
            vid = str(vr.get("videoId") or "")
            if len(vid) != 11 or f"yt_{vid}" in seen:
                continue
            title = re.sub(r"\s+", " ", _read_yt_text(vr.get("title"))).strip()
            if not title:
                continue
            owner = vr.get("ownerText") or vr.get("longBylineText") or {}
            author = _read_yt_text(owner) or "YouTube"
            handle_m = re.search(r'"canonicalBaseUrl": "/(@[^"]+)"', json.dumps(owner, ensure_ascii=False))
            hashtags = extract_hashtags(title, limit=8)
            dur_text = _read_yt_text(vr.get("lengthText")).strip()
            parts = [int(p) for p in dur_text.split(":") if p.isdigit()]
            dur = parts[0] * 3600 + parts[1] * 60 + parts[2] if len(parts) == 3 else (parts[0] * 60 + parts[1] if len(parts) == 2 else 0)
            is_short = 0 < dur <= 65 or "#short" in title.lower()
            cat = classify_category(title, author, default_cat="HUMOR", is_short=is_short)
            if is_blocked(title, author, hashtags, cat):
                continue
            view_raw = _read_yt_text(vr.get("viewCountText")).lower()
            views = 0
            vm = re.search(r"([\d.,]+)\s*(mil(?:lones|lón)?|m|k)?", view_raw)
            if vm:
                num = vm.group(1).replace(".", "").replace(",", ".") if (not vm.group(2) and vm.group(1).count(".") >= 1 and len(vm.group(1).split(".")[-1]) == 3) else vm.group(1).replace(",", ".")
                try:
                    base = float(num)
                    suf = vm.group(2) or ""
                    mult = 1_000_000.0 if suf.startswith("m") and suf != "mil" else (1_000.0 if suf in ("k", "mil") else 1.0)
                    views = int(base * mult)
                except Exception:
                    pass
            likes = int(views * 0.04)
            comments = int(views * 0.003)
            published = _read_yt_text(vr.get("publishedTimeText"))
            seen.add(f"yt_{vid}")
            out.append({
                "id": f"yt_{vid}",
                "title": title[:130],
                "description": f"Tendencia en español de {author} en YouTube",
                "creatorName": author,
                "creatorHandle": handle_m.group(1) if handle_m else "",
                "platform": "YOUTUBE",
                "category": cat,
                "region": region,
                "thumbnailUrl": f"https://i.ytimg.com/vi/{vid}/hqdefault.jpg",
                "videoUrl": f"https://www.youtube.com/watch?v={vid}",
                "directStreamUrl": None,
                "embedUrl": f"https://www.youtube-nocookie.com/embed/{vid}?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es",
                "playbackSource": "YOUTUBE_EMBED",
                "views": views,
                "likes": likes,
                "comments": comments,
                "shares": 0,
                "engagementEstimated": True,
                "durationSeconds": dur,
                "publishedLabel": published or "Tendencia · YouTube",
                "publishedAtMs": relative_published_ms(published),
                "tags": list(dict.fromkeys(hashtags + ["YouTube", region, cat])),
                "isVertical": is_short,
                "viralScore": viral_score(views, likes, comments),
            })
    return out


PER_PLATFORM = 120
MIN_PER_COUNTRY = 20


def merge_with_previous(fresh: list[dict], previous: list[dict]) -> list[dict]:
    """Fresh videos first, then still-valid older ones, without letting any country vanish."""
    fresh_ids = {v["id"] for v in fresh}
    pool = [*fresh, *(v for v in previous if v["id"] not in fresh_ids)]
    kept: dict[str, dict] = {}
    per_country: dict[str, int] = {}
    for v in pool:
        region = v.get("region", "ALL_HISPANIC")
        if per_country.get(region, 0) < MIN_PER_COUNTRY:
            kept[v["id"]] = v
            per_country[region] = per_country.get(region, 0) + 1
    for v in pool:
        if len(kept) >= PER_PLATFORM:
            break
        kept.setdefault(v["id"], v)
    return [v for v in pool if v["id"] in kept]


def load_previous(path: Path) -> list[dict]:
    if not path.exists():
        return []
    try:
        videos = json.loads(path.read_text(encoding="utf-8")).get("videos", [])
    except (OSError, ValueError) as err:
        print(f"Ignoring unreadable previous feed: {err!r}")
        return []
    return [
        v for v in videos
        if (v.get("thumbnailUrl") or "").strip()
        and not is_expired(v["thumbnailUrl"])
        and v.get("creatorName") != "instagram"  # collected before handles were parsed correctly
        and not is_blocked(v.get("title", ""), v.get("creatorName", ""), v.get("tags", []), v.get("category", ""))
    ]


def render_feed(videos: list[dict]) -> str:
    """One video per line: compact to download and readable in a git diff."""
    header = json.dumps(datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"))
    rows = ",\n".join(json.dumps(v, ensure_ascii=False, separators=(",", ":")) for v in videos)
    return f'{{"updatedAt":{header},"version":7,"videos":[\n{rows}\n]}}\n'


def main() -> None:
    out_path = Path("feeds/viral_feed.json")
    previous = load_previous(out_path)
    combined: list[dict] = []
    summary = []
    fresh_total = 0
    collectors = {
        "TIKTOK": collect_tiktok,
        "INSTAGRAM": collect_instagram,
        "FACEBOOK": collect_facebook,
        "YOUTUBE": collect_youtube,
    }

    def run(platform: str) -> list[dict]:
        try:
            return collectors[platform](set())
        except Exception as err:  # one broken network must not take the other three down
            print(f"[{platform}] collector failed: {err!r}")
            return []

    with ThreadPoolExecutor(max_workers=len(collectors)) as pool:
        results = dict(zip(collectors, pool.map(run, collectors)))

    for platform, fresh in results.items():
        fresh_total += len(fresh)
        merged = merge_with_previous(fresh, [v for v in previous if v.get("platform") == platform])
        combined += merged
        summary.append(f"{platform}={len(merged)} ({len(fresh)} nuevos)")

    if not fresh_total:
        raise SystemExit("No source returned videos; keeping the previous feed untouched.")

    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(render_feed(combined), encoding="utf-8")
    countries: dict[str, int] = {}
    for v in combined:
        countries[v["region"]] = countries.get(v["region"], 0) + 1
    print(f"Updated viral_feed.json v7: {' '.join(summary)} TOTAL={len(combined)} {countries}")


if __name__ == "__main__":
    main()
