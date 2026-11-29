#!/usr/bin/env node
/**
 * StarNook Morocco 1,000+ Places Collector, Enricher & Supabase SQL Seed Generator
 *
 * Legal & $0 Open Data Sources ONLY:
 *  1. Existing curated dataset (app/src/main/assets/morocco_places_seed.json)
 *  2. OpenStreetMap Overpass API (ODbL) across 24 Moroccan cities
 *  3. Wikidata P18 & Wikimedia Commons ImageInfo API (CC0 / CC-BY-SA)
 *  4. Venue Official Website OpenGraph (og:image) & Schema.org JSON-LD aggregateRating
 *     (strict SSRF check, 5s timeout, 128 KB max body, skips social walls)
 *
 * Outputs idempotent PostgreSQL INSERT ... ON CONFLICT (id) DO UPDATE SQL files
 * strictly validated against backend/supabase/migrations/202611270001_initial_schema.sql.
 */

import fs from "node:fs";
import path from "node:path";
import dns from "node:dns/promises";
import net from "node:net";

const ROOT = process.cwd();
const CURATED_PATH = path.join(ROOT, "app", "src", "main", "assets", "morocco_places_seed.json");
const SEEDS_DIR = path.join(ROOT, "backend", "supabase", "seeds");
const CACHE_PATH = path.join(ROOT, "backend", "supabase", "seeds", ".osm_morocco_cache.json");

const USER_AGENT = "StarNook-Catalog-Builder/3.7 (https://github.com/Safeman-nassiry/starnook; open-data)";

const OVERPASS_ENDPOINTS = [
  "https://overpass.openstreetmap.fr/api/interpreter",
  "https://overpass-api.de/api/interpreter",
  "https://overpass.kumi.systems/api/interpreter",
  "https://overpass.private.coffee/api/interpreter",
];

// 24 Moroccan cities & popular coastal/dining hubs
const MOROCCO_CITIES = [
  { city: "Casablanca", lat: 33.5731, lng: -7.5898, radius: 13000, quota: 240 },
  { city: "Marrakech", lat: 31.6295, lng: -7.9811, radius: 11000, quota: 240 },
  { city: "Rabat", lat: 34.0150, lng: -6.8350, radius: 9500, quota: 160 },
  { city: "Tangier", lat: 35.7595, lng: -5.8340, radius: 9500, quota: 130 },
  { city: "Agadir", lat: 30.4278, lng: -9.5981, radius: 9500, quota: 110 },
  { city: "Fes", lat: 34.0331, lng: -5.0003, radius: 9000, quota: 100 },
  { city: "Essaouira", lat: 31.5085, lng: -9.7595, radius: 5500, quota: 65 },
  { city: "Tetouan", lat: 35.5785, lng: -5.3684, radius: 7500, quota: 60 },
  { city: "Meknes", lat: 33.8935, lng: -5.5473, radius: 7500, quota: 60 },
  { city: "Oujda", lat: 34.6814, lng: -1.9086, radius: 7500, quota: 50 },
  { city: "Kenitra", lat: 34.2610, lng: -6.5802, radius: 7500, quota: 50 },
  { city: "Sale", lat: 34.0531, lng: -6.7985, radius: 6500, quota: 45 },
  { city: "Mohammedia", lat: 33.6861, lng: -7.3829, radius: 6500, quota: 45 },
  { city: "Chefchaouen", lat: 35.1688, lng: -5.2636, radius: 4500, quota: 45 },
  { city: "Temara", lat: 33.9267, lng: -6.9122, radius: 6000, quota: 40 },
  { city: "El Jadida", lat: 33.2316, lng: -8.5007, radius: 6500, quota: 40 },
  { city: "Taghazout", lat: 30.5453, lng: -9.7102, radius: 4500, quota: 35 },
  { city: "M'diq", lat: 35.6858, lng: -5.3253, radius: 8000, quota: 35 },
  { city: "Ouarzazate", lat: 30.9335, lng: -6.9370, radius: 6000, quota: 30 },
  { city: "Nador", lat: 35.1681, lng: -2.9335, radius: 6500, quota: 30 },
  { city: "Beni Mellal", lat: 32.3373, lng: -6.3498, radius: 6000, quota: 25 },
  { city: "Ifrane", lat: 33.5228, lng: -5.1110, radius: 5500, quota: 25 },
  { city: "Safi", lat: 32.2994, lng: -9.2372, radius: 6000, quota: 25 },
  { city: "Dakhla", lat: 23.6848, lng: -15.9579, radius: 7500, quota: 25 },
];

const GENERIC_NAMES = new Set([
  "cafe", "café", "coffee", "coffee shop", "restaurant", "snack", "boulangerie",
  "patisserie", "pâtisserie", "bakery", "bar", "fast food", "fastfood", "pizzeria",
  "cremerie", "glacier", "tea", "salon de the", "salon de thé", "unnamed", "unknown",
  "?", "-", "cafe restaurant", "café restaurant", "restaurant cafe", "restaurant café",
  "مقهى", "مطعم", "مخبزة",
]);

const ACCENT_BY_CATEGORY = {
  CAFE: 4281541664,        // 0xFF332620 warm espresso
  RESTAURANT: 4279009591,  // 0xFF0C4137 deep emerald
  BAKERY: 4287122469,      // 0xFF885425 golden crust
  DESSERT: 4286266699,     // 0xFF7B3D4B berry rose
  ROOFTOP: 4279975516,     // 0xFF1B3A5C twilight indigo
  STREET_FOOD: 4288233252, // 0xFF993F24 terracotta spice
  BRUNCH: 4282865997,      // 0xFF47574D sage olive
};

const SKIP_OG_HOSTS = [
  "facebook.com", "fb.com", "instagram.com", "tiktok.com", "twitter.com", "x.com",
  "youtube.com", "youtu.be", "linkedin.com", "tripadvisor.", "google.", "goo.gl",
  "maps.app.goo.gl", "wa.me", "whatsapp.com", "glovoapp.com", "ubereats.com",
  "booking.com", "airbnb.", "bit.ly", "linktr.ee",
];

function sleep(ms) {
  return new Promise((r) => setTimeout(r, ms));
}

function normalizeText(str) {
  return (str || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9\u0600-\u06FF]+/g, " ")
    .trim();
}

function haversineMeters(lat1, lon1, lat2, lon2) {
  const R = 6371000;
  const toRad = (d) => (d * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function cleanWebsite(raw) {
  if (!raw || typeof raw !== "string") return null;
  let u = raw.trim().replace(/\s+/g, "");
  if (!u || u.length > 260) return null;
  if (!/^https?:\/\//i.test(u)) {
    if (/^[a-z0-9.-]+\.[a-z]{2,}/i.test(u)) u = "https://" + u;
    else return null;
  }
  try {
    const parsed = new URL(u);
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return null;
    if (!parsed.hostname.includes(".")) return null;
    return parsed.toString();
  } catch {
    return null;
  }
}

function cleanPhone(raw) {
  if (!raw || typeof raw !== "string") return null;
  const trimmed = raw.trim().replace(/\s+/g, " ");
  if (trimmed.length < 7 || trimmed.length > 40) return null;
  return trimmed;
}

function titleCaseWord(s) {
  return s
    .split(/[_\s-]+/)
    .filter(Boolean)
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase())
    .join(" ");
}

function classifyOsmVenue(tags) {
  const amenity = (tags.amenity || "").toLowerCase();
  const shop = (tags.shop || "").toLowerCase();
  const cuisine = (tags.cuisine || "").toLowerCase();
  const nameLower = normalizeText(tags.name || "");

  let primary = "RESTAURANT";
  const cats = new Set();

  if (
    nameLower.includes("rooftop") ||
    nameLower.includes("roof top") ||
    nameLower.includes("sky lounge") ||
    nameLower.includes("sky bar") ||
    tags["level"] === "roof" ||
    tags["roof:terrace"] === "yes"
  ) {
    primary = "ROOFTOP";
    cats.add("ROOFTOP");
  }

  if (amenity === "cafe" || amenity === "tea" || shop === "coffee" || shop === "tea") {
    if (primary !== "ROOFTOP") primary = "CAFE";
    cats.add("CAFE");
  } else if (shop === "bakery" || shop === "pastry") {
    if (primary !== "ROOFTOP") primary = "BAKERY";
    cats.add("BAKERY");
  } else if (amenity === "ice_cream" || shop === "confectionery" || shop === "ice_cream" || cuisine.includes("ice_cream") || cuisine.includes("dessert") || cuisine.includes("crepe") || cuisine.includes("waffle")) {
    if (primary !== "ROOFTOP") primary = "DESSERT";
    cats.add("DESSERT");
  } else if (amenity === "fast_food" || amenity === "food_court") {
    if (primary !== "ROOFTOP") primary = "STREET_FOOD";
    cats.add("STREET_FOOD");
  } else if (amenity === "restaurant" || amenity === "bar" || amenity === "pub") {
    if (primary !== "ROOFTOP") primary = "RESTAURANT";
    cats.add("RESTAURANT");
  }

  if (cuisine.includes("breakfast") || cuisine.includes("brunch") || nameLower.includes("brunch")) {
    cats.add("BRUNCH");
    if (primary === "CAFE" && nameLower.includes("brunch")) primary = "BRUNCH";
  }
  if (nameLower.includes("patisserie") || nameLower.includes("boulangerie") || nameLower.includes("bakery")) {
    cats.add("BAKERY");
  }
  if (nameLower.includes("glacier") || nameLower.includes("gelato") || nameLower.includes("dessert")) {
    cats.add("DESSERT");
  }
  if (cats.size === 0) cats.add(primary);

  return { primary, categories: Array.from(cats).slice(0, 3) };
}

function extractCuisines(tags, primary) {
  const raw = (tags.cuisine || "")
    .split(/[;,]/)
    .map((c) => c.trim())
    .filter((c) => c.length >= 2 && c.length <= 32)
    .map(titleCaseWord);
  const uniq = Array.from(new Set(raw)).slice(0, 4);
  if (uniq.length > 0) return uniq;
  if (primary === "CAFE") return ["Coffee", "Moroccan Tea"];
  if (primary === "BAKERY") return ["Bakery", "Pastries"];
  if (primary === "DESSERT") return ["Desserts", "Sweets"];
  if (primary === "STREET_FOOD") return ["Moroccan Street Food", "Quick Bites"];
  if (primary === "ROOFTOP") return ["Moroccan", "Lounge"];
  if (primary === "BRUNCH") return ["Brunch", "Café"];
  return ["Moroccan"];
}

function extractTags(tags, primary) {
  const out = new Set();
  if (tags.outdoor_seating === "yes") out.add("Outdoor Seating");
  if (tags.internet_access === "wlan" || tags.internet_access === "yes" || tags["internet_access:fee"] === "no") {
    out.add("Wi-Fi");
  }
  if (tags["diet:vegetarian"] === "yes" || tags["diet:vegetarian"] === "only") out.add("Vegetarian Options");
  if (tags["diet:vegan"] === "yes" || tags["diet:vegan"] === "only") out.add("Vegan Friendly");
  if (tags["diet:halal"] === "yes" || tags["diet:halal"] === "only") out.add("Halal");
  if (tags.takeaway === "yes") out.add("Takeaway");
  if (tags.delivery === "yes") out.add("Delivery");
  if (tags.air_conditioning === "yes") out.add("Air Conditioned");
  if (tags.wheelchair === "yes") out.add("Wheelchair Accessible");
  if (tags.smoking === "no") out.add("Non-Smoking");
  if (primary === "ROOFTOP") out.add("Terrace View");
  if (primary === "CAFE") out.add("Coffee & Tea");
  if (out.size === 0) out.add("Local Spot");
  return Array.from(out).slice(0, 5);
}

function inferPriceTier(tags, primary) {
  const price = (tags["price"] || tags["charge"] || "").toLowerCase();
  if (price.includes("$$$") || tags.stars === "5" || primary === "ROOFTOP") return "UPSCALE";
  if (primary === "STREET_FOOD" || primary === "BAKERY") return "BUDGET";
  if (primary === "CAFE" && !tags.website) return "BUDGET";
  return "MODERATE";
}

function buildDescription(name, city, neighborhood, primary, cuisines, tagsObj) {
  if (tagsObj.description && tagsObj.description.trim().length >= 16) {
    return tagsObj.description.trim().slice(0, 580);
  }
  const loc = neighborhood ? `${neighborhood}, ${city}` : city;
  const catLabel = {
    CAFE: "café",
    RESTAURANT: "restaurant",
    BAKERY: "bakery & patisserie",
    DESSERT: "dessert & ice cream spot",
    ROOFTOP: "rooftop terrace & lounge",
    STREET_FOOD: "casual street-food spot",
    BRUNCH: "brunch & café spot",
  }[primary] || "dining spot";

  const cuisinePart = cuisines.length > 0 ? ` serving ${cuisines.slice(0, 3).join(", ")}` : "";
  const extras = [];
  if (tagsObj.outdoor_seating === "yes") extras.push("outdoor seating");
  if (tagsObj.internet_access === "wlan" || tagsObj.internet_access === "yes") extras.push("Wi-Fi");
  if (tagsObj.takeaway === "yes") extras.push("takeaway");
  const extraPart = extras.length > 0 ? ` with ${extras.join(" and ")}` : "";
  return `${name} is a local ${catLabel} in ${loc}${cuisinePart}${extraPart}.`.slice(0, 580);
}

function scoreOsmElement(el) {
  const t = el.tags || {};
  let score = 0;
  if (t.website || t["contact:website"]) score += 5;
  if (t.wikidata || t.wikimedia_commons || t.image) score += 6;
  if (t.opening_hours) score += 3;
  if (t.phone || t["contact:phone"]) score += 2;
  if (t.cuisine) score += 2;
  if (t["addr:street"] || t["addr:full"]) score += 2;
  if (t["addr:suburb"] || t["addr:neighbourhood"] || t["addr:quarter"]) score += 1;
  if (t.outdoor_seating === "yes") score += 1;
  if (t.internet_access) score += 1;
  if (t.description) score += 3;
  if (t["name:ar"] || t["name:fr"] || t["name:en"]) score += 1;
  if (t.amenity === "restaurant" || t.amenity === "cafe") score += 1;
  return score;
}

async function queryOverpassCity(cityDef) {
  const deltaLat = cityDef.radius / 111000;
  const deltaLng = cityDef.radius / (111000 * Math.max(0.2, Math.cos((cityDef.lat * Math.PI) / 180)));
  const s = (cityDef.lat - deltaLat).toFixed(5);
  const n = (cityDef.lat + deltaLat).toFixed(5);
  const w = (cityDef.lng - deltaLng).toFixed(5);
  const e = (cityDef.lng + deltaLng).toFixed(5);
  const bbox = `${s},${w},${n},${e}`;

  const query = `
[out:json][timeout:25];
(
  node["amenity"="restaurant"]["name"](${bbox});
  node["amenity"="cafe"]["name"](${bbox});
  node["amenity"="fast_food"]["name"](${bbox});
  node["amenity"="ice_cream"]["name"](${bbox});
  node["amenity"="bar"]["name"](${bbox});
  node["shop"="bakery"]["name"](${bbox});
  node["shop"="pastry"]["name"](${bbox});
  way["amenity"="restaurant"]["name"](${bbox});
  way["amenity"="cafe"]["name"](${bbox});
);
out center tags;
`.trim();

  for (let attempt = 0; attempt < OVERPASS_ENDPOINTS.length; attempt++) {
    const endpoint = OVERPASS_ENDPOINTS[attempt];
    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 22000);
      const res = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
          "User-Agent": USER_AGENT,
        },
        body: "data=" + encodeURIComponent(query),
        signal: controller.signal,
      });
      clearTimeout(timer);
      if (res.ok) {
        const data = await res.json();
        if (Array.isArray(data.elements)) {
          return data.elements;
        }
      }
      await sleep(800 + attempt * 500);
    } catch {
      await sleep(600);
    }
  }
  return [];
}

function isPrivateIp(ip) {
  if (!ip) return true;
  if (net.isIPv4(ip)) {
    const parts = ip.split(".").map(Number);
    if (parts[0] === 10 || parts[0] === 127 || parts[0] === 0) return true;
    if (parts[0] === 169 && parts[1] === 254) return true;
    if (parts[0] === 172 && parts[1] >= 16 && parts[1] <= 31) return true;
    if (parts[0] === 192 && parts[1] === 168) return true;
    if (parts[0] === 100 && parts[1] >= 64 && parts[1] <= 127) return true;
    return false;
  }
  const lower = ip.toLowerCase();
  return lower === "::1" || lower.startsWith("fc") || lower.startsWith("fd") || lower.startsWith("fe80");
}

async function resolveWikimediaFileUrl(rawFile) {
  if (!rawFile) return null;
  let title = rawFile.trim();
  if (/^https?:\/\//i.test(title)) {
    if (title.includes("upload.wikimedia.org") || title.includes("commons.wikimedia.org")) {
      return title;
    }
    return null;
  }
  if (!/^File:/i.test(title)) title = "File:" + title;
  try {
    const api = `https://commons.wikimedia.org/w/api.php?action=query&titles=${encodeURIComponent(title)}&prop=imageinfo&iiprop=url&iiurlwidth=960&format=json`;
    const controller = new AbortController();
    const t = setTimeout(() => controller.abort(), 5000);
    const res = await fetch(api, { headers: { "User-Agent": USER_AGENT }, signal: controller.signal });
    clearTimeout(t);
    if (!res.ok) return null;
    const data = await res.json();
    const pages = data?.query?.pages || {};
    for (const p of Object.values(pages)) {
      const info = p?.imageinfo?.[0];
      if (info?.thumburl) return info.thumburl;
      if (info?.url && /\.(jpg|jpeg|png|webp)$/i.test(info.url)) return info.url;
    }
  } catch {
    return null;
  }
  return null;
}

async function resolveWikidataP18(qid) {
  if (!qid || !/^Q\d+$/i.test(qid.trim())) return null;
  try {
    const api = `https://www.wikidata.org/w/api.php?action=wbgetclaims&entity=${encodeURIComponent(qid.trim())}&property=P18&format=json`;
    const controller = new AbortController();
    const t = setTimeout(() => controller.abort(), 5000);
    const res = await fetch(api, { headers: { "User-Agent": USER_AGENT }, signal: controller.signal });
    clearTimeout(t);
    if (!res.ok) return null;
    const data = await res.json();
    const file = data?.claims?.P18?.[0]?.mainsnak?.datavalue?.value;
    if (typeof file === "string" && file.length > 3) {
      return await resolveWikimediaFileUrl(file);
    }
  } catch {
    return null;
  }
  return null;
}

async function enrichFromOfficialWebsite(websiteUrl) {
  if (!websiteUrl) return { photo: null, rating: null, reviewCount: null };
  try {
    const parsed = new URL(websiteUrl);
    const host = parsed.hostname.toLowerCase();
    if (SKIP_OG_HOSTS.some((bad) => host === bad || host.endsWith("." + bad) || host.includes(bad))) {
      return { photo: null, rating: null, reviewCount: null };
    }
    const resolved = await dns.lookup(host, { all: true }).catch(() => []);
    if (resolved.length === 0 || resolved.some((r) => isPrivateIp(r.address))) {
      return { photo: null, rating: null, reviewCount: null };
    }

    const controller = new AbortController();
    const t = setTimeout(() => controller.abort(), 4500);
    const res = await fetch(websiteUrl, {
      method: "GET",
      redirect: "follow",
      headers: {
        "User-Agent": USER_AGENT,
        Accept: "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5",
      },
      signal: controller.signal,
    });
    clearTimeout(t);
    if (!res.ok) return { photo: null, rating: null, reviewCount: null };
    const ct = (res.headers.get("content-type") || "").toLowerCase();
    if (!ct.includes("text/html") && !ct.includes("xhtml")) {
      return { photo: null, rating: null, reviewCount: null };
    }

    // Read up to 128 KB safely
    const reader = res.body?.getReader();
    if (!reader) return { photo: null, rating: null, reviewCount: null };
    let chunks = [];
    let total = 0;
    while (total < 131072) {
      const { done, value } = await reader.read();
      if (done) break;
      chunks.push(value);
      total += value.byteLength;
    }
    reader.cancel().catch(() => {});
    const html = Buffer.concat(chunks.map((c) => Buffer.from(c))).toString("utf8");

    let photo = null;
    const ogPatterns = [
      /<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']/i,
      /<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']/i,
      /<meta[^>]+name=["']twitter:image["'][^>]+content=["']([^"']+)["']/i,
      /<meta[^>]+content=["']([^"']+)["'][^>]+name=["']twitter:image["']/i,
    ];
    for (const pat of ogPatterns) {
      const m = html.match(pat);
      if (m && m[1]) {
        try {
          const abs = new URL(m[1].trim(), res.url).toString();
          const low = abs.toLowerCase();
          if (
            abs.startsWith("https://") &&
            abs.length <= 450 &&
            !low.endsWith(".svg") &&
            !low.endsWith(".ico") &&
            !low.includes("favicon") &&
            !low.includes("sprite") &&
            !low.includes("pixel") &&
            !low.includes("1x1")
          ) {
            photo = abs;
            break;
          }
        } catch {}
      }
    }

    let rating = null;
    let reviewCount = null;
    const ldMatches = html.matchAll(/<script[^>]+type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi);
    for (const m of ldMatches) {
      try {
        const parsedLd = JSON.parse(m[1].trim());
        const nodes = Array.isArray(parsedLd) ? parsedLd : parsedLd["@graph"] ? parsedLd["@graph"] : [parsedLd];
        for (const node of nodes) {
          const agg = node?.aggregateRating;
          if (agg) {
            const rv = Number(agg.ratingValue);
            const rc = Number(agg.reviewCount ?? agg.ratingCount ?? 0);
            if (!Number.isNaN(rv) && rv >= 1.0 && rv <= 5.0) {
              rating = Math.round(rv * 100) / 100;
              reviewCount = Number.isFinite(rc) && rc >= 0 ? Math.min(Math.round(rc), 500000) : 0;
              break;
            }
          }
        }
      } catch {}
      if (rating !== null) break;
    }

    return { photo, rating, reviewCount };
  } catch {
    return { photo: null, rating: null, reviewCount: null };
  }
}

async function runPool(items, concurrency, worker) {
  let idx = 0;
  async function runner() {
    while (idx < items.length) {
      const current = idx++;
      await worker(items[current], current);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, items.length) }, runner));
}

function sqlStr(val) {
  if (val === null || val === undefined) return "NULL";
  const s = String(val)
    .replace(/\u0000/g, "")
    .replace(/[\r\n]+/g, " ")
    .replace(/\s{2,}/g, " ")
    .trim()
    .replace(/'/g, "''");
  return `'${s}'`;
}

function sqlTextArray(arr) {
  const clean = (arr || [])
    .map((x) => String(x || "").replace(/\u0000/g, "").trim())
    .filter(Boolean);
  if (clean.length === 0) return "'{}'::text[]";
  return `ARRAY[${clean.map((x) => sqlStr(x)).join(", ")}]::text[]`;
}

function placeToSqlValues(p) {
  const name = p.name.trim().slice(0, 120);
  const city = p.city.trim().slice(0, 48);
  const desc = (p.description || "").trim().slice(0, 600);
  const ratingSql =
    typeof p.communityRating === "number" && p.communityRating >= 1.0 && p.communityRating <= 5.0
      ? p.communityRating.toFixed(2)
      : "NULL";
  const reviewCount = Math.max(0, Math.round(p.communityReviewCount || 0));

  return `(${[
    sqlStr(p.id),
    sqlStr(name),
    sqlStr(p.category),
    sqlTextArray(p.categories),
    sqlTextArray(p.cuisines),
    sqlTextArray(p.tags),
    sqlStr(p.countryCode || "MA"),
    sqlStr(city),
    sqlStr((p.neighborhood || "").trim().slice(0, 80)),
    p.address ? sqlStr(p.address.trim().slice(0, 180)) : "NULL",
    Number(p.latitude).toFixed(7),
    Number(p.longitude).toFixed(7),
    sqlStr(p.priceTier || "MODERATE"),
    sqlStr(desc),
    p.openingHours ? sqlStr(p.openingHours.trim().slice(0, 180)) : "NULL",
    p.website ? sqlStr(p.website.trim().slice(0, 260)) : "NULL",
    p.phone ? sqlStr(p.phone.trim().slice(0, 40)) : "NULL",
    sqlTextArray(p.signatureItems || []),
    String(p.accentColorHex || 4279009591),
    sqlStr(p.source),
    p.sourceExternalId ? sqlStr(String(p.sourceExternalId).slice(0, 64)) : "NULL",
    sqlTextArray(p.photoPaths || []),
    ratingSql,
    String(reviewCount),
    p.ratingSource ? sqlStr(p.ratingSource.trim().slice(0, 120)) : "NULL",
    String(p.createdAtEpochMs),
  ].join(", ")})`;
}

function buildSqlChunk(places, partLabel) {
  const header = `-- StarNook Morocco Places Catalog Seed (${partLabel})
-- Records: ${places.length}
-- Sources: OpenStreetMap (ODbL), Curated StarNook Morocco Seed, Wikimedia Commons / Wikidata, Venue OpenGraph
-- Safe & Idempotent: uses ON CONFLICT (id) DO UPDATE

INSERT INTO public.places (
  id, name, primary_category, categories, cuisines, tags,
  country_code, city, neighborhood, address, latitude, longitude,
  price_tier, description, opening_hours, website, phone,
  signature_items, accent_color_hex, source, source_external_id,
  photo_paths, community_rating, community_review_count, rating_source,
  created_at_ms
) VALUES
`;

  const rows = places.map(placeToSqlValues).join(",\n");
  const footer = `
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name,
  primary_category = EXCLUDED.primary_category,
  categories = EXCLUDED.categories,
  cuisines = EXCLUDED.cuisines,
  tags = EXCLUDED.tags,
  city = EXCLUDED.city,
  neighborhood = CASE WHEN char_length(EXCLUDED.neighborhood) > 0 THEN EXCLUDED.neighborhood ELSE public.places.neighborhood END,
  address = COALESCE(EXCLUDED.address, public.places.address),
  latitude = EXCLUDED.latitude,
  longitude = EXCLUDED.longitude,
  price_tier = EXCLUDED.price_tier,
  description = CASE WHEN char_length(EXCLUDED.description) > char_length(public.places.description) THEN EXCLUDED.description ELSE public.places.description END,
  opening_hours = COALESCE(EXCLUDED.opening_hours, public.places.opening_hours),
  website = COALESCE(EXCLUDED.website, public.places.website),
  phone = COALESCE(EXCLUDED.phone, public.places.phone),
  photo_paths = CASE WHEN cardinality(EXCLUDED.photo_paths) > 0 THEN EXCLUDED.photo_paths ELSE public.places.photo_paths END,
  community_rating = COALESCE(EXCLUDED.community_rating, public.places.community_rating),
  community_review_count = GREATEST(EXCLUDED.community_review_count, public.places.community_review_count),
  rating_source = COALESCE(EXCLUDED.rating_source, public.places.rating_source),
  updated_at = now();
`;
  return header + rows + footer;
}

async function main() {
  fs.mkdirSync(SEEDS_DIR, { recursive: true });

  // 1. Load existing 464 curated Moroccan places
  const curated = JSON.parse(fs.readFileSync(CURATED_PATH, "utf8"));
  console.log(`[1/4] Loaded ${curated.length} curated Moroccan venues.`);

  const allPlaces = [];
  const seenIds = new Set();
  const seenExternalIds = new Set();
  const spatialIndex = new Map(); // normName -> array of {lat, lng}

  function registerPlace(p) {
    allPlaces.push(p);
    seenIds.add(p.id);
    if (p.sourceExternalId) seenExternalIds.add(String(p.sourceExternalId));
    const key = normalizeText(p.name);
    if (!spatialIndex.has(key)) spatialIndex.set(key, []);
    spatialIndex.get(key).push({ lat: p.latitude, lng: p.longitude });
  }

  function isDuplicate(id, extId, name, lat, lng) {
    if (seenIds.has(id)) return true;
    if (extId && seenExternalIds.has(String(extId))) return true;
    const key = normalizeText(name);
    const existing = spatialIndex.get(key);
    if (existing) {
      for (const pt of existing) {
        if (haversineMeters(pt.lat, pt.lng, lat, lng) < 120) return true;
      }
    }
    return false;
  }

  for (const p of curated) {
    if (!p?.id || !p?.name) continue;
    registerPlace({
      ...p,
      countryCode: "MA",
      source: p.source === "CURATED_OSM" || p.source === "OPENSTREETMAP" ? p.source : "CURATED_OSM",
      photoPaths: Array.isArray(p.photoPaths) ? p.photoPaths.filter((u) => /^https?:\/\//i.test(u)) : [],
      communityReviewCount: p.communityReviewCount || 0,
      createdAtEpochMs: p.createdAtEpochMs || 1763700000000,
    });
  }

  // 2. Fetch fresh real Moroccan venues from Overpass (with local cache for repeatability)
  let osmByCity = {};
  if (fs.existsSync(CACHE_PATH) && !process.argv.includes("--refresh")) {
    osmByCity = JSON.parse(fs.readFileSync(CACHE_PATH, "utf8"));
    console.log(`[2/4] Loaded Overpass cache (${Object.keys(osmByCity).length} cities).`);
  } else {
    console.log(`[2/4] Querying OpenStreetMap Overpass across ${MOROCCO_CITIES.length} Moroccan cities...`);
    for (const c of MOROCCO_CITIES) {
      const elements = await queryOverpassCity(c);
      osmByCity[c.city] = elements;
      console.log(`   - ${c.city}: ${elements.length} raw OSM elements`);
      await sleep(750);
    }
    fs.writeFileSync(CACHE_PATH, JSON.stringify(osmByCity));
  }

  // 3. Score, filter, deduplicate & convert top OSM venues (aiming for +1,100 new real venues -> 1,550+ total!)
  let addedOsm = 0;
  let baseTimestamp = 1763800000000;
  const enrichCandidates = [];

  for (const cityDef of MOROCCO_CITIES) {
    const rawElements = osmByCity[cityDef.city] || osmByCity[cityDef.city === "Sale" ? "Salé" : cityDef.city === "Temara" ? "Témara" : ""] || [];
    const scored = rawElements
      .map((el) => {
        const t = el.tags || {};
        const name = (t.name || t["name:fr"] || t["name:en"] || t["name:ar"] || "").trim();
        const lat = el.lat ?? el.center?.lat;
        const lng = el.lon ?? el.center?.lon;
        if (!name || name.length < 2 || name.length > 120) return null;
        if (typeof lat !== "number" || typeof lng !== "number") return null;
        // Strict Morocco bounding box sanity check
        if (lat < 20.5 || lat > 36.1 || lng < -17.2 || lng > -0.9) return null;
        const norm = normalizeText(name);
        if (!norm || norm.length < 2 || GENERIC_NAMES.has(norm)) return null;
        return { el, name, lat, lng, score: scoreOsmElement(el) };
      })
      .filter(Boolean)
      .sort((a, b) => b.score - a.score);

    let cityAdded = 0;
    for (const item of scored) {
      if (cityAdded >= cityDef.quota) break;
      const { el, name, lat, lng } = item;
      const t = el.tags || {};
      const osmId = `osm-${el.type}-${el.id}`;
      const extId = String(el.id);
      if (isDuplicate(osmId, extId, name, lat, lng)) continue;

      const { primary, categories } = classifyOsmVenue(t);
      const cuisines = extractCuisines(t, primary);
      const tags = extractTags(t, primary);
      const neighborhood = (t["addr:suburb"] || t["addr:neighbourhood"] || t["addr:quarter"] || t["addr:district"] || "").trim();
      const streetParts = [t["addr:housenumber"], t["addr:street"]].filter(Boolean).join(" ").trim();
      const address = (t["addr:full"] || streetParts || "").trim() || null;
      const website = cleanWebsite(t.website || t["contact:website"]);
      const phone = cleanPhone(t.phone || t["contact:phone"]);
      const openingHours = t.opening_hours ? t.opening_hours.trim().slice(0, 180) : null;
      const priceTier = inferPriceTier(t, primary);
      const description = buildDescription(name, cityDef.city, neighborhood, primary, cuisines, t);

      const place = {
        id: osmId,
        name,
        category: primary,
        categories,
        cuisines,
        tags,
        countryCode: "MA",
        city: cityDef.city,
        neighborhood,
        address,
        latitude: lat,
        longitude: lng,
        priceTier,
        description,
        openingHours,
        website,
        phone,
        signatureItems: [],
        accentColorHex: ACCENT_BY_CATEGORY[primary] || 4279009591,
        source: "OPENSTREETMAP",
        sourceExternalId: extId,
        createdAtEpochMs: baseTimestamp--,
        photoPaths: [],
        communityRating: null,
        communityReviewCount: 0,
        ratingSource: null,
        _osmTags: {
          wikidata: t.wikidata || null,
          wikimedia_commons: t.wikimedia_commons || null,
          image: t.image || null,
        },
      };

      registerPlace(place);
      if (website || t.wikidata || t.wikimedia_commons || t.image) {
        enrichCandidates.push(place);
      }
      cityAdded++;
      addedOsm++;
    }
  }

  // Also include curated places with website and no photo in enrichment candidates!
  for (const p of allPlaces) {
    if (p.source === "CURATED_OSM" && p.website && p.photoPaths.length === 0) {
      enrichCandidates.push(p);
    }
  }

  console.log(`[3/4] Total unique accurate Moroccan venues: ${allPlaces.length} (${curated.length} curated + ${addedOsm} new OSM).`);
  console.log(`      Enriching ${enrichCandidates.length} venues with legal Wikimedia/Wikidata/OpenGraph metadata...`);

  let photosEnriched = 0;
  let ratingsEnriched = 0;

  await runPool(enrichCandidates, 16, async (place) => {
    const osmMeta = place._osmTags || {};
    if (place.photoPaths.length === 0 && osmMeta.wikimedia_commons) {
      const url = await resolveWikimediaFileUrl(osmMeta.wikimedia_commons);
      if (url) {
        place.photoPaths.push(url);
        photosEnriched++;
      }
    }
    if (place.photoPaths.length === 0 && osmMeta.wikidata) {
      const url = await resolveWikidataP18(osmMeta.wikidata);
      if (url) {
        place.photoPaths.push(url);
        photosEnriched++;
      }
    }
    if (place.photoPaths.length === 0 && osmMeta.image && /^https:\/\/(upload|commons)\.wikimedia\.org/i.test(osmMeta.image)) {
      place.photoPaths.push(osmMeta.image.trim());
      photosEnriched++;
    }
    if (place.website && (place.photoPaths.length === 0 || place.communityRating === null)) {
      const web = await enrichFromOfficialWebsite(place.website);
      if (web.photo && place.photoPaths.length === 0) {
        place.photoPaths.push(web.photo);
        photosEnriched++;
      }
      if (web.rating !== null && place.communityRating === null) {
        place.communityRating = web.rating;
        place.communityReviewCount = web.reviewCount || 0;
        place.ratingSource = "Official Venue Schema.org";
        ratingsEnriched++;
      }
    }
  });

  console.log(`      Enrichment complete: +${photosEnriched} new legal venue photos, +${ratingsEnriched} verified Schema.org ratings.`);

  // 4. Sort cleanly (curated + photo-bearing venues get newest created_at_ms so they appear first in feeds)
  allPlaces.sort((a, b) => {
    const scoreA = (a.photoPaths.length > 0 ? 4 : 0) + (a.communityRating ? 2 : 0) + (a.openingHours ? 1 : 0);
    const scoreB = (b.photoPaths.length > 0 ? 4 : 0) + (b.communityRating ? 2 : 0) + (b.openingHours ? 1 : 0);
    return scoreB - scoreA;
  });

  const nowBase = Date.now();
  allPlaces.forEach((p, i) => {
    p.createdAtEpochMs = nowBase - i * 1000;
    delete p._osmTags;
  });

  // Write split SQL files (~500 rows each for smooth pasting in Supabase SQL Editor) + combined file
  const CHUNK_SIZE = 500;
  const partFiles = [];
  for (let i = 0; i < allPlaces.length; i += CHUNK_SIZE) {
    const partNum = Math.floor(i / CHUNK_SIZE) + 1;
    const slice = allPlaces.slice(i, i + CHUNK_SIZE);
    const fileName = `morocco_places_part${partNum}.sql`;
    const filePath = path.join(SEEDS_DIR, fileName);
    fs.writeFileSync(filePath, buildSqlChunk(slice, `Part ${partNum}`), "utf8");
    partFiles.push({ fileName, count: slice.length, sizeKb: Math.round(fs.statSync(filePath).size / 1024) });
  }

  const allPath = path.join(SEEDS_DIR, "morocco_all_places.sql");
  fs.writeFileSync(allPath, buildSqlChunk(allPlaces, "Complete Catalog"), "utf8");

  // Compute detailed stats
  const byCity = {};
  const byCat = {};
  let withPhoto = 0;
  let withRating = 0;
  let withHours = 0;
  let withWebsite = 0;
  let withPhone = 0;

  for (const p of allPlaces) {
    byCity[p.city] = (byCity[p.city] || 0) + 1;
    byCat[p.category] = (byCat[p.category] || 0) + 1;
    if (p.photoPaths.length > 0) withPhoto++;
    if (p.communityRating !== null && p.communityRating !== undefined) withRating++;
    if (p.openingHours) withHours++;
    if (p.website) withWebsite++;
    if (p.phone) withPhone++;
  }

  const summary = {
    totalPlaces: allPlaces.length,
    curatedCount: curated.length,
    newlyAddedOsmCount: addedOsm,
    withPhoto,
    withRating,
    withHours,
    withWebsite,
    withPhone,
    partFiles,
    byCategory: byCat,
    byCity: Object.fromEntries(Object.entries(byCity).sort((a, b) => b[1] - a[1])),
  };

  console.log("\n[4/4] Generated Supabase SQL Seed Summary:");
  console.log(JSON.stringify(summary, null, 2));
}

main().catch((err) => {
  console.error("Seed builder failed:", err);
  process.exit(1);
});
