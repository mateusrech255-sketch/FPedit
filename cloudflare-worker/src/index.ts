const GEMINI_INTERACTIONS_URL =
  "https://generativelanguage.googleapis.com/v1beta/interactions";
const FIREBASE_AUTH_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const FIREBASE_APP_CHECK_JWKS_URL =
  "https://firebaseappcheck.googleapis.com/v1/jwks";

const MAX_BODY_BYTES = 10 * 1024 * 1024; // 10 MB
const MAX_BASE64_IMAGE_CHARS = 8 * 1024 * 1024; // ~6 MB raw image
const MAX_MEDIA_PROMPT_CHARS = 4_000;
const MAX_TEXT_PROMPT_CHARS = 16_000;
const INTERACTION_ID_REGEX = /^[A-Za-z0-9_.:-]{1,256}$/;

const IMAGE_MODELS = new Set([
  "gemini-nano-banana-3",
  "gemini-nano-banana-2.1",
]);
const VIDEO_MODELS = new Set(["gemini-omni-1.2-flash"]);
const TEXT_MODELS = new Set(["gemini-4-hydrogen", "gemini-3.5-flash-lite"]);

const ALLOWED_IMAGE_MIME_TYPES = new Set([
  "image/png",
  "image/jpeg",
  "image/webp",
]);
const ALLOWED_IMAGE_ASPECT_RATIOS = new Set([
  "16:9",
  "9:16",
  "1:1",
  "4:3",
  "3:4",
]);
const ALLOWED_IMAGE_SIZES = new Set(["1K", "2K"]);

const ALLOWED_VIDEO_ASPECT_RATIOS = new Set(["16:9", "9:16"]);
const ALLOWED_VIDEO_RESOLUTIONS = new Set(["360p", "720p"]);
const ALLOWED_VIDEO_DURATIONS = new Set([
  "3s",
  "4s",
  "5s",
  "6s",
  "7s",
  "8s",
  "9s",
  "10s",
]);

const RATE_LIMIT_WINDOW_SEC = 600; // 10 minutos
const IP_MAX_REQUESTS_PER_WINDOW = 30;
const UID_MEDIA_MAX_REQUESTS_PER_WINDOW = 15;
const UID_TEXT_MAX_REQUESTS_PER_WINDOW = 30;

const PLAN_MONTHLY_CREDITS: Record<string, number> = {
  free: 0,
  creator: 50,
  pro: 120,
  studio: 260,
};

interface WorkerEnv extends Env {
  GEMINI_API_KEY: string;
}

interface JwtHeader {
  alg?: string;
  kid?: string;
  typ?: string;
}

interface FirebaseJwtPayload {
  aud?: string | string[];
  iss?: string;
  sub?: string;
  exp?: number;
  iat?: number;
  email?: string;
  email_verified?: boolean;
}

interface JwkKey extends JsonWebKey {
  kid?: string;
}

interface JwksResponse {
  keys?: JwkKey[];
}

interface SanitizedInputPart {
  type: "text" | "image";
  text?: string;
  mime_type?: string;
  data?: string;
}

interface SanitizedResponseFormat {
  type: "image" | "video";
  mime_type?: string;
  aspect_ratio?: string;
  image_size?: string;
  resolution?: string;
  duration?: string;
}

interface SanitizedInteractionRequest {
  model: string;
  input: SanitizedInputPart[];
  previous_interaction_id?: string;
  response_modalities?: string[];
  response_format?: SanitizedResponseFormat;
}

interface ValidatedPayloadResult {
  sanitized: SanitizedInteractionRequest;
  category: "image" | "video" | "text";
  creditCost: number;
}

interface ValidationError {
  status: number;
  message: string;
}

interface UserCreditRow {
  uid: string;
  plan: string;
  credits_balance: number;
}

function jsonResponse(
  body: Record<string, unknown>,
  status: number,
  extraHeaders?: Record<string, string>
): Response {
  const headers: Record<string, string> = {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
    ...extraHeaders,
  };
  return new Response(JSON.stringify(body), { status, headers });
}

function base64UrlToUint8Array(input: string): Uint8Array {
  const padded =
    input.replace(/-/g, "+").replace(/_/g, "/") +
    "=".repeat((4 - (input.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

async function fetchJwks(jwksUrl: string): Promise<JwkKey[]> {
  const cache = caches.default;
  const cacheKey = new Request(jwksUrl);
  const cached = await cache.match(cacheKey);
  if (cached) {
    const data = (await cached.json()) as JwksResponse;
    if (Array.isArray(data.keys) && data.keys.length > 0) {
      return data.keys;
    }
  }

  const response = await fetch(jwksUrl);
  if (!response.ok) {
    throw new Error(`Failed to fetch JWKS: ${response.status}`);
  }

  const clone = response.clone();
  const data = (await response.json()) as JwksResponse;
  const keys = Array.isArray(data.keys) ? data.keys : [];

  if (keys.length > 0) {
    const headers = new Headers(clone.headers);
    if (!headers.has("Cache-Control")) {
      headers.set("Cache-Control", "public, max-age=3600");
    }
    await cache.put(
      cacheKey,
      new Response(clone.body, { status: clone.status, headers })
    );
  }

  return keys;
}

async function verifyRs256Jwt(
  token: string,
  jwksUrl: string
): Promise<FirebaseJwtPayload> {
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw new Error("Invalid JWT format");
  }

  const [headerB64, payloadB64, signatureB64] = parts;
  const decoder = new TextDecoder();
  const header = JSON.parse(
    decoder.decode(base64UrlToUint8Array(headerB64))
  ) as JwtHeader;
  const payload = JSON.parse(
    decoder.decode(base64UrlToUint8Array(payloadB64))
  ) as FirebaseJwtPayload;

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported JWT algorithm or missing kid");
  }

  const now = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== "number" || payload.exp <= now) {
    throw new Error("Token expired");
  }
  if (typeof payload.iat !== "number" || payload.iat > now + 300) {
    throw new Error("Invalid token issue time");
  }

  const keys = await fetchJwks(jwksUrl);
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Matching signing key not found");
  }

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signedData = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  const signatureBytes = base64UrlToUint8Array(signatureB64);
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    signatureBytes,
    signedData
  );

  if (!valid) {
    throw new Error("Invalid token signature");
  }

  return payload;
}

async function verifyFirebaseIdToken(
  token: string,
  projectId: string
): Promise<FirebaseJwtPayload> {
  const payload = await verifyRs256Jwt(token, FIREBASE_AUTH_JWKS_URL);
  if (payload.aud !== projectId) {
    throw new Error("Invalid token audience");
  }
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new Error("Invalid token issuer");
  }
  if (!payload.sub || payload.sub.trim().length === 0) {
    throw new Error("Missing token subject");
  }
  return payload;
}

async function verifyFirebaseAppCheckToken(
  token: string,
  projectNumber: string,
  expectedAppId: string
): Promise<FirebaseJwtPayload> {
  const payload = await verifyRs256Jwt(token, FIREBASE_APP_CHECK_JWKS_URL);
  const expectedProjectAud = `projects/${projectNumber}`;
  const audValid = Array.isArray(payload.aud)
    ? payload.aud.includes(expectedProjectAud)
    : payload.aud === expectedProjectAud;

  if (!audValid) {
    throw new Error("Invalid App Check audience");
  }
  if (payload.iss !== `https://firebaseappcheck.googleapis.com/${projectNumber}`) {
    throw new Error("Invalid App Check issuer");
  }
  if (expectedAppId && payload.sub !== expectedAppId) {
    throw new Error("Invalid App Check app ID");
  }
  return payload;
}

function isAdminUser(payload: FirebaseJwtPayload, env: WorkerEnv): boolean {
  if (!payload.email || payload.email_verified !== true) return false;
  const admins = (env.ADMIN_EMAILS ?? "")
    .split(",")
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean);
  return admins.includes(payload.email.toLowerCase());
}

async function readBoundedText(
  request: Request,
  maxBytes: number
): Promise<{ text?: string; tooLarge?: boolean }> {
  const contentLengthHeader = request.headers.get("Content-Length");
  if (contentLengthHeader) {
    const declared = Number(contentLengthHeader);
    if (Number.isFinite(declared) && declared > maxBytes) {
      return { tooLarge: true };
    }
  }

  const reader = request.body?.getReader();
  if (!reader) {
    return { text: "" };
  }

  const chunks: Uint8Array[] = [];
  let totalBytes = 0;

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    totalBytes += value.byteLength;
    if (totalBytes > maxBytes) {
      await reader.cancel();
      return { tooLarge: true };
    }
    chunks.push(value);
  }

  const merged = new Uint8Array(totalBytes);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return { text: new TextDecoder().decode(merged) };
}

function validateAndSanitizeRequest(
  raw: unknown
): { ok: true; value: ValidatedPayloadResult } | { ok: false; error: ValidationError } {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
    return { ok: false, error: { status: 400, message: "Invalid JSON object" } };
  }

  const body = raw as Record<string, unknown>;
  const model = body.model;
  if (typeof model !== "string") {
    return { ok: false, error: { status: 400, message: "Missing model" } };
  }

  const category: "image" | "video" | "text" | null = IMAGE_MODELS.has(model)
    ? "image"
    : VIDEO_MODELS.has(model)
      ? "video"
      : TEXT_MODELS.has(model)
        ? "text"
        : null;

  if (!category) {
    return { ok: false, error: { status: 403, message: "Model not allowed" } };
  }

  // Bloqueia campos perigosos/caros (ex.: tools com Google Search pago)
  if (body.tools !== undefined || body.generation_config !== undefined) {
    return {
      ok: false,
      error: {
        status: 403,
        message: "Parâmetros avançados não permitidos pelo cliente.",
      },
    };
  }

  let previousInteractionId: string | undefined;
  if (body.previous_interaction_id !== undefined && body.previous_interaction_id !== null) {
    if (
      category === "text" ||
      typeof body.previous_interaction_id !== "string" ||
      !INTERACTION_ID_REGEX.test(body.previous_interaction_id)
    ) {
      return {
        ok: false,
        error: { status: 400, message: "Invalid previous_interaction_id" },
      };
    }
    previousInteractionId = body.previous_interaction_id;
  }

  // Validar array input
  if (!Array.isArray(body.input) || body.input.length === 0 || body.input.length > 2) {
    return {
      ok: false,
      error: { status: 400, message: "Input deve ser um array com 1 ou 2 blocos." },
    };
  }

  const sanitizedInputs: SanitizedInputPart[] = [];
  let imageCount = 0;
  let textCount = 0;
  const maxTextChars =
    category === "text" ? MAX_TEXT_PROMPT_CHARS : MAX_MEDIA_PROMPT_CHARS;

  for (const item of body.input) {
    if (!item || typeof item !== "object" || Array.isArray(item)) {
      return { ok: false, error: { status: 400, message: "Invalid input part" } };
    }
    const part = item as Record<string, unknown>;
    if (part.type === "text") {
      if (typeof part.text !== "string" || part.text.trim().length === 0) {
        return { ok: false, error: { status: 400, message: "Prompt de texto vazio" } };
      }
      if (part.text.length > maxTextChars) {
        return {
          ok: false,
          error: {
            status: 400,
            message: `Prompt excede o limite de ${maxTextChars} caracteres.`,
          },
        };
      }
      textCount++;
      sanitizedInputs.push({ type: "text", text: part.text });
    } else if (part.type === "image") {
      if (category === "text") {
        return {
          ok: false,
          error: { status: 403, message: "Imagens não são permitidas neste modelo." },
        };
      }
      imageCount++;
      if (imageCount > 1) {
        return {
          ok: false,
          error: { status: 400, message: "Máximo de 1 imagem base por requisição." },
        };
      }
      if (
        typeof part.mime_type !== "string" ||
        !ALLOWED_IMAGE_MIME_TYPES.has(part.mime_type.toLowerCase())
      ) {
        return { ok: false, error: { status: 400, message: "MIME type de imagem não suportado." } };
      }
      if (
        typeof part.data !== "string" ||
        part.data.length === 0 ||
        part.data.length > MAX_BASE64_IMAGE_CHARS
      ) {
        return {
          ok: false,
          error: { status: 413, message: "Imagem base excede o tamanho máximo permitido." },
        };
      }
      sanitizedInputs.push({
        type: "image",
        mime_type: part.mime_type.toLowerCase(),
        data: part.data,
      });
    } else {
      return {
        ok: false,
        error: { status: 403, message: "Tipo de conteúdo de entrada não permitido." },
      };
    }
  }

  if (textCount === 0) {
    return {
      ok: false,
      error: { status: 400, message: "É necessário informar um prompt de texto." },
    };
  }

  // Reconstrução estrita do payload por categoria
  if (category === "text") {
    return {
      ok: true,
      value: {
        sanitized: {
          model,
          input: sanitizedInputs,
        },
        category: "text",
        creditCost: 0,
      },
    };
  }

  const rawFormat =
    body.response_format && typeof body.response_format === "object" && !Array.isArray(body.response_format)
      ? (body.response_format as Record<string, unknown>)
      : {};

  if (category === "image") {
    const aspectRatio =
      typeof rawFormat.aspect_ratio === "string" ? rawFormat.aspect_ratio : "16:9";
    if (!ALLOWED_IMAGE_ASPECT_RATIOS.has(aspectRatio)) {
      return { ok: false, error: { status: 400, message: "Formato de imagem inválido." } };
    }

    const imageSize =
      typeof rawFormat.image_size === "string" ? rawFormat.image_size : "2K";
    if (!ALLOWED_IMAGE_SIZES.has(imageSize)) {
      return {
        ok: false,
        error: {
          status: 403,
          message: "Resolução de imagem não permitida (apenas 1K ou 2K).",
        },
      };
    }

    const mimeType =
      typeof rawFormat.mime_type === "string"
        ? rawFormat.mime_type.toLowerCase()
        : "image/png";
    if (!ALLOWED_IMAGE_MIME_TYPES.has(mimeType)) {
      return { ok: false, error: { status: 400, message: "MIME de saída inválido." } };
    }

    const sanitized: SanitizedInteractionRequest = {
      model,
      input: sanitizedInputs,
      response_modalities: ["image"],
      response_format: {
        type: "image",
        mime_type: mimeType,
        aspect_ratio: aspectRatio,
        image_size: imageSize,
      },
    };
    if (previousInteractionId) {
      sanitized.previous_interaction_id = previousInteractionId;
    }

    return {
      ok: true,
      value: {
        sanitized,
        category: "image",
        creditCost: 2,
      },
    };
  }

  // category === "video"
  const videoFormat: SanitizedResponseFormat = { type: "video" };

  if (rawFormat.aspect_ratio !== undefined && rawFormat.aspect_ratio !== null) {
    if (
      typeof rawFormat.aspect_ratio !== "string" ||
      !ALLOWED_VIDEO_ASPECT_RATIOS.has(rawFormat.aspect_ratio)
    ) {
      return {
        ok: false,
        error: { status: 400, message: "Formato de vídeo inválido (use 16:9 ou 9:16)." },
      };
    }
    videoFormat.aspect_ratio = rawFormat.aspect_ratio;
  } else if (!previousInteractionId) {
    videoFormat.aspect_ratio = "16:9";
  }

  const resolution =
    typeof rawFormat.resolution === "string"
      ? rawFormat.resolution.toLowerCase()
      : "720p";
  if (!ALLOWED_VIDEO_RESOLUTIONS.has(resolution)) {
    return {
      ok: false,
      error: {
        status: 403,
        message: "Resolução de vídeo não permitida (apenas 360p ou 720p).",
      },
    };
  }
  if (rawFormat.resolution !== undefined && rawFormat.resolution !== null) {
    videoFormat.resolution = resolution;
  }

  let durationSec = 10;
  if (rawFormat.duration !== undefined && rawFormat.duration !== null) {
    if (
      typeof rawFormat.duration !== "string" ||
      !ALLOWED_VIDEO_DURATIONS.has(rawFormat.duration.toLowerCase())
    ) {
      return {
        ok: false,
        error: {
          status: 403,
          message: "Duração de vídeo não permitida (máximo 10s por geração).",
        },
      };
    }
    videoFormat.duration = rawFormat.duration.toLowerCase();
    durationSec = Number(videoFormat.duration.replace("s", "")) || 10;
  }

  const creditCost =
    resolution === "360p"
      ? durationSec <= 5
        ? 4
        : 8
      : durationSec <= 5
        ? 12
        : 24;

  const sanitized: SanitizedInteractionRequest = {
    model,
    input: sanitizedInputs,
    response_format: videoFormat,
  };
  if (previousInteractionId) {
    sanitized.previous_interaction_id = previousInteractionId;
  }

  return {
    ok: true,
    value: {
      sanitized,
      category: "video",
      creditCost,
    },
  };
}

async function checkAndIncrementRateLimit(
  db: D1Database,
  bucketKey: string,
  limit: number,
  windowSec: number
): Promise<{ allowed: boolean; retryAfterSec: number }> {
  const nowSec = Math.floor(Date.now() / 1000);
  const newWindowEnd = nowSec + windowSec;

  const row = await db
    .prepare(
      `INSERT INTO rate_limits (bucket_key, count, window_end)
       VALUES (?1, 1, ?2)
       ON CONFLICT(bucket_key) DO UPDATE SET
         count = CASE WHEN window_end <= ?3 THEN 1 ELSE count + 1 END,
         window_end = CASE WHEN window_end <= ?3 THEN ?2 ELSE window_end END
       RETURNING count, window_end`
    )
    .bind(bucketKey, newWindowEnd, nowSec)
    .first<{ count: number; window_end: number }>();

  const count = row?.count ?? 1;
  const windowEnd = row?.window_end ?? newWindowEnd;
  return {
    allowed: count <= limit,
    retryAfterSec: Math.max(1, windowEnd - nowSec),
  };
}

async function ensureUserCreditAccount(
  db: D1Database,
  uid: string,
  email: string | undefined,
  starterCredits: number,
  admin: boolean
): Promise<UserCreditRow> {
  const nowMs = Date.now();
  const initialPlan = admin ? "admin" : "free";
  await db
    .prepare(
      `INSERT INTO user_credits (uid, email, plan, credits_balance, updated_at)
       VALUES (?1, ?2, ?3, ?4, ?5)
       ON CONFLICT(uid) DO NOTHING`
    )
    .bind(uid, email ?? null, initialPlan, starterCredits, nowMs)
    .run();

  const row = await db
    .prepare("SELECT uid, plan, credits_balance FROM user_credits WHERE uid = ?1")
    .bind(uid)
    .first<UserCreditRow>();

  return (
    row ?? {
      uid,
      plan: initialPlan,
      credits_balance: starterCredits,
    }
  );
}

async function debitUserCredits(
  db: D1Database,
  uid: string,
  cost: number
): Promise<{ debited: boolean; remaining: number }> {
  const nowMs = Date.now();
  const updated = await db
    .prepare(
      `UPDATE user_credits
       SET credits_balance = credits_balance - ?1, updated_at = ?2
       WHERE uid = ?3 AND credits_balance >= ?1
       RETURNING credits_balance`
    )
    .bind(cost, nowMs, uid)
    .first<{ credits_balance: number }>();

  if (updated) {
    return { debited: true, remaining: updated.credits_balance };
  }

  const current = await db
    .prepare("SELECT credits_balance FROM user_credits WHERE uid = ?1")
    .bind(uid)
    .first<{ credits_balance: number }>();
  return { debited: false, remaining: current?.credits_balance ?? 0 };
}

async function refundUserCredits(
  db: D1Database,
  uid: string,
  cost: number
): Promise<void> {
  await db
    .prepare(
      `UPDATE user_credits
       SET credits_balance = credits_balance + ?1, updated_at = ?2
       WHERE uid = ?3`
    )
    .bind(cost, Date.now(), uid)
    .run();
}

async function recordUsageLedger(
  db: D1Database,
  uid: string,
  model: string,
  cost: number,
  status: string
): Promise<void> {
  await db
    .prepare(
      `INSERT INTO usage_ledger (id, uid, model, cost_credits, status, created_at)
       VALUES (?1, ?2, ?3, ?4, ?5, ?6)`
    )
    .bind(crypto.randomUUID(), uid, model, cost, status, Date.now())
    .run();
}

export default {
  async fetch(
    request: Request,
    env: WorkerEnv,
    ctx: ExecutionContext
  ): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({ status: "ok", service: "fpedit-gemini-proxy" }, 200);
    }

    if (
      !(
        (request.method === "POST" && url.pathname === "/v1beta/interactions") ||
        (request.method === "GET" && url.pathname === "/v1/credits")
      )
    ) {
      return jsonResponse({ error: "Not found" }, 404);
    }

    if (!env.GEMINI_API_KEY) {
      console.error(
        JSON.stringify({ event: "config_error", reason: "missing_gemini_api_key" })
      );
      return jsonResponse(
        { error: "Server configuration error: missing API key" },
        500
      );
    }

    // 1. Verificar Firebase Auth ID Token
    const authHeader = request.headers.get("Authorization") ?? "";
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match) {
      return jsonResponse({ error: "Missing Authorization Bearer token" }, 401);
    }

    let userPayload: FirebaseJwtPayload;
    try {
      userPayload = await verifyFirebaseIdToken(
        match[1].trim(),
        env.FIREBASE_PROJECT_ID
      );
    } catch (err) {
      const reason = err instanceof Error ? err.message : "Unauthorized";
      console.warn(JSON.stringify({ event: "auth_failed", reason }));
      return jsonResponse({ error: `Unauthorized: ${reason}` }, 401);
    }

    const uid = userPayload.sub!;
    const admin = isAdminUser(userPayload, env);
    const starterCredits = Math.max(0, Number(env.FREE_STARTER_CREDITS ?? "2") || 0);

    // 2. Verificar Firebase App Check (Play Integrity)
    const appCheckToken = request.headers.get("X-Firebase-AppCheck")?.trim();
    const enforceAppCheck = String(env.ENFORCE_APP_CHECK).toLowerCase() === "true";
    let appCheckVerified = false;

    if (appCheckToken) {
      try {
        await verifyFirebaseAppCheckToken(
          appCheckToken,
          env.FIREBASE_PROJECT_NUMBER,
          env.FIREBASE_ANDROID_APP_ID
        );
        appCheckVerified = true;
      } catch (err) {
        const reason = err instanceof Error ? err.message : "Invalid App Check token";
        console.warn(JSON.stringify({ event: "app_check_failed", uid, reason }));
        return jsonResponse({ error: `Unauthorized App Check: ${reason}` }, 401);
      }
    } else if (enforceAppCheck) {
      console.warn(JSON.stringify({ event: "app_check_missing_blocked", uid }));
      return jsonResponse(
        { error: "App Check verification required. Update FPedit from Google Play." },
        401
      );
    }

    // Endpoint para consulta de saldo de créditos
    if (request.method === "GET" && url.pathname === "/v1/credits") {
      const account = await ensureUserCreditAccount(
        env.CREDITS_DB,
        uid,
        userPayload.email,
        starterCredits,
        admin
      );
      const resolvedPlan = admin ? "admin" : account.plan;
      return jsonResponse(
        {
          uid,
          plan: resolvedPlan,
          creditsBalance: account.credits_balance,
          monthlyQuota: PLAN_MONTHLY_CREDITS[resolvedPlan] ?? 0,
          isAdmin: admin || account.plan === "admin",
        },
        200
      );
    }

    // 3. Rate limiting por IP na borda D1 (proteção contra rodízio de contas)
    const clientIp = request.headers.get("CF-Connecting-IP") ?? "unknown";
    const ipLimit = await checkAndIncrementRateLimit(
      env.CREDITS_DB,
      `ip:${clientIp}`,
      IP_MAX_REQUESTS_PER_WINDOW,
      RATE_LIMIT_WINDOW_SEC
    );
    if (!ipLimit.allowed) {
      console.warn(JSON.stringify({ event: "rate_limit_ip", uid, clientIp }));
      return jsonResponse(
        {
          error: "Muitas requisições vindas desta rede. Aguarde alguns minutos.",
          code: "rate_limited",
        },
        429,
        { "Retry-After": String(ipLimit.retryAfterSec) }
      );
    }

    // 4. Ler e limitar tamanho do corpo (máx. 10 MB)
    const bodyRead = await readBoundedText(request, MAX_BODY_BYTES);
    if (bodyRead.tooLarge) {
      return jsonResponse(
        { error: "Arquivo ou requisição muito grande (máximo 10 MB)." },
        413
      );
    }

    let parsedJson: unknown;
    try {
      parsedJson = JSON.parse(bodyRead.text ?? "");
    } catch {
      return jsonResponse({ error: "Invalid JSON request body" }, 400);
    }

    // 5. Validar estritamente modelo, resoluções, durações e reconstruir JSON limpo
    const validation = validateAndSanitizeRequest(parsedJson);
    if (!validation.ok) {
      console.warn(
        JSON.stringify({
          event: "payload_rejected",
          uid,
          status: validation.error.status,
          reason: validation.error.message,
        })
      );
      return jsonResponse({ error: validation.error.message }, validation.error.status);
    }

    const { sanitized, category, creditCost } = validation.value;

    // 6. Rate limiting por UID (separado entre mídia e texto)
    const uidBucket = category === "text" ? `uid_text:${uid}` : `uid_media:${uid}`;
    const uidMax =
      category === "text"
        ? UID_TEXT_MAX_REQUESTS_PER_WINDOW
        : UID_MEDIA_MAX_REQUESTS_PER_WINDOW;
    const uidLimit = await checkAndIncrementRateLimit(
      env.CREDITS_DB,
      uidBucket,
      uidMax,
      RATE_LIMIT_WINDOW_SEC
    );
    if (!uidLimit.allowed) {
      console.warn(JSON.stringify({ event: "rate_limit_uid", uid, category }));
      return jsonResponse(
        {
          error: "Você atingiu o limite temporário de gerações. Tente novamente em alguns minutos.",
          code: "rate_limited",
        },
        429,
        { "Retry-After": String(uidLimit.retryAfterSec) }
      );
    }

    // 7. Controle atômico de créditos por usuário (D1 SQLite)
    const account = await ensureUserCreditAccount(
      env.CREDITS_DB,
      uid,
      userPayload.email,
      starterCredits,
      admin
    );
    const bypassDebit = admin || account.plan === "admin" || creditCost === 0;
    let remainingCredits = account.credits_balance;

    if (!bypassDebit) {
      const debit = await debitUserCredits(env.CREDITS_DB, uid, creditCost);
      remainingCredits = debit.remaining;
      if (!debit.debited) {
        console.warn(
          JSON.stringify({
            event: "insufficient_credits",
            uid,
            model: sanitized.model,
            required: creditCost,
            remaining: remainingCredits,
          })
        );
        return jsonResponse(
          {
            error: `Créditos insuficientes. Esta ação custa ${creditCost} crédito(s) e você tem ${remainingCredits}.`,
            code: "insufficient_credits",
            requiredCredits: creditCost,
            remainingCredits,
          },
          402
        );
      }
    }

    // 8. Encaminhar payload sanitizado ao Gemini e fazer streaming da resposta
    const startedAt = Date.now();
    let upstreamResponse: Response;
    try {
      upstreamResponse = await fetch(GEMINI_INTERACTIONS_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": env.GEMINI_API_KEY,
        },
        body: JSON.stringify(sanitized),
      });
    } catch (err) {
      if (!bypassDebit) {
        await refundUserCredits(env.CREDITS_DB, uid, creditCost);
        ctx.waitUntil(
          recordUsageLedger(env.CREDITS_DB, uid, sanitized.model, creditCost, "refunded_network_error")
        );
      }
      console.error(
        JSON.stringify({
          event: "upstream_network_error",
          uid,
          model: sanitized.model,
          error: err instanceof Error ? err.message : String(err),
        })
      );
      return jsonResponse({ error: "Erro de comunicação com o servidor de IA." }, 502);
    }

    if (!upstreamResponse.ok && !bypassDebit) {
      await refundUserCredits(env.CREDITS_DB, uid, creditCost);
      remainingCredits += creditCost;
      ctx.waitUntil(
        recordUsageLedger(
          env.CREDITS_DB,
          uid,
          sanitized.model,
          creditCost,
          `refunded_http_${upstreamResponse.status}`
        )
      );
    } else if (upstreamResponse.ok) {
      ctx.waitUntil(
        recordUsageLedger(
          env.CREDITS_DB,
          uid,
          sanitized.model,
          bypassDebit ? 0 : creditCost,
          "completed"
        )
      );
    }

    console.log(
      JSON.stringify({
        event: "gemini_interaction_proxied",
        uid,
        model: sanitized.model,
        category,
        creditCost: bypassDebit ? 0 : creditCost,
        remainingCredits,
        appCheckVerified,
        status: upstreamResponse.status,
        durationMs: Date.now() - startedAt,
      })
    );

    const responseHeaders = new Headers();
    const contentType = upstreamResponse.headers.get("Content-Type");
    if (contentType) {
      responseHeaders.set("Content-Type", contentType);
    }
    responseHeaders.set("Cache-Control", "no-store");
    responseHeaders.set("X-Content-Type-Options", "nosniff");
    responseHeaders.set("X-Credits-Cost", String(bypassDebit ? 0 : creditCost));
    responseHeaders.set("X-Credits-Remaining", String(remainingCredits));

    return new Response(upstreamResponse.body, {
      status: upstreamResponse.status,
      headers: responseHeaders,
    });
  },
} satisfies ExportedHandler<WorkerEnv>;
