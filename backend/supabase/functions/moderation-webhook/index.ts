// StarNook Moderation & Notification Webhook Edge Function (Deno / Supabase Edge Functions)
// Security controls:
// - HMAC-SHA256 signature verification (X-StarNook-Signature) with constant-time compare
// - Timestamp replay window protection (X-StarNook-Timestamp <= 300s skew)
// - Idempotency deduplication via public.webhook_deliveries (delivery_id)
// - Sanitized structured failure logging without exposing secrets or PII

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const MAX_SKEW_SECONDS = 300;

export async function verifyHmacSignature(
  secret: string,
  timestampSec: string,
  rawBody: string,
  signatureHex: string,
): Promise<boolean> {
  if (!secret || !timestampSec || !signatureHex) return false;
  const ts = Number(timestampSec);
  if (!Number.isFinite(ts)) return false;
  const nowSec = Math.floor(Date.now() / 1000);
  if (Math.abs(nowSec - ts) > MAX_SKEW_SECONDS) return false;

  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signed = await crypto.subtle.sign("HMAC", key, encoder.encode(`${timestampSec}.${rawBody}`));
  const expectedHex = Array.from(new Uint8Array(signed))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");

  const cleanSig = signatureHex.trim().toLowerCase().replace(/^sha256=/, "");
  if (cleanSig.length !== expectedHex.length) return false;

  // Constant-time comparison
  let diff = 0;
  for (let i = 0; i < expectedHex.length; i++) {
    diff |= expectedHex.charCodeAt(i) ^ cleanSig.charCodeAt(i);
  }
  return diff === 0;
}

async function sha256Hex(raw: string): Promise<string> {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(raw));
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), { status: 405 });
  }

  const webhookSecret = Deno.env.get("STARNOOK_WEBHOOK_SECRET") ?? "";
  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

  if (!webhookSecret || !supabaseUrl || !serviceRoleKey) {
    return new Response(JSON.stringify({ error: "Webhook service misconfigured" }), { status: 500 });
  }

  const rawBody = await req.text();
  const sig = req.headers.get("x-starnook-signature") ?? "";
  const ts = req.headers.get("x-starnook-timestamp") ?? "";
  const deliveryId = req.headers.get("x-starnook-delivery-id") ?? "";

  if (!deliveryId) {
    return new Response(JSON.stringify({ error: "Missing X-StarNook-Delivery-Id" }), { status: 400 });
  }

  const valid = await verifyHmacSignature(webhookSecret, ts, rawBody, sig);
  if (!valid) {
    return new Response(JSON.stringify({ error: "Invalid signature or expired timestamp" }), { status: 401 });
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);
  const payloadHash = await sha256Hex(rawBody);

  // Idempotency guard: ignore duplicate deliveries cleanly with 200 OK
  const { error: dedupErr } = await supabase
    .from("webhook_deliveries")
    .insert({
      delivery_id: deliveryId,
      event_type: req.headers.get("x-starnook-event") ?? "moderation.report",
      payload_sha256: payloadHash,
    });

  if (dedupErr) {
    if (dedupErr.code === "23505") {
      return new Response(JSON.stringify({ status: "duplicate_ignored", deliveryId }), { status: 200 });
    }
    console.error("Webhook delivery ledger error", dedupErr.code);
    return new Response(JSON.stringify({ error: "Retryable ledger failure" }), { status: 503 });
  }

  const event = JSON.parse(rawBody);
  if (event?.type === "INSERT" && event?.table === "violation_reports") {
    const record = event.record;
    if (record?.id) {
      await supabase
        .from("violation_reports")
        .update({ status: "reviewing" })
        .eq("id", record.id)
        .eq("status", "open");
    }
  }

  return new Response(JSON.stringify({ status: "processed", deliveryId }), { status: 200 });
});
