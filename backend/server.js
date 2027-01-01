import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

// Lightweight .env loader (never overrides existing environment variables)
function loadLocalEnv() {
  const envPath = path.join(__dirname, ".env");
  if (!fs.existsSync(envPath)) return;
  const content = fs.readFileSync(envPath, "utf8");
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#")) continue;
    const eqIndex = line.indexOf("=");
    if (eqIndex <= 0) continue;
    const key = line.slice(0, eqIndex).trim();
    let value = line.slice(eqIndex + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    if (!(key in process.env)) {
      process.env[key] = value;
    }
  }
}

loadLocalEnv();

const VERSION = "1.1.0";
const MAX_BODY_BYTES = 2 * 1024 * 1024;
const MAX_HISTORY_MESSAGES = 30;
const MAX_MESSAGE_CHARS = 16000;
const ALLOWED_ROLES = new Set(["user", "assistant", "system"]);

export function readConfig(env = process.env) {
  const activeProvider = String(env.VYROX_ACTIVE_PROVIDER || "openai_compatible")
    .trim()
    .toLowerCase();
  const allowedOrigins = String(env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);

  return {
    port: Number(env.PORT || 8080),
    activeProvider,
    allowedOrigins,
    appToken: String(env.VYROX_APP_TOKEN || "").trim(),
    rateLimitPerMin: Math.max(5, Number(env.RATE_LIMIT_PER_MIN || 30)),
    upstreamTimeoutMs: Math.max(5000, Number(env.UPSTREAM_TIMEOUT_MS || 45000)),
    // OpenAI-compatible provider (Groq free tier, OpenRouter free models, Mistral, Ollama, etc.)
    providerBaseUrl: String(env.PROVIDER_BASE_URL || "").trim().replace(/\/$/, ""),
    providerApiKey: String(env.PROVIDER_API_KEY || "").trim(),
    providerModel: String(env.PROVIDER_MODEL || "").trim(),
    // Google Gemini REST API (server-side only)
    geminiApiKey: String(env.GEMINI_API_KEY || "").trim(),
    geminiModel: String(env.GEMINI_MODEL || "").trim(),
    // Optional web search tool
    webSearchProvider: String(env.WEB_SEARCH_PROVIDER || "").trim(),
    webSearchApiKey: String(env.WEB_SEARCH_API_KEY || "").trim(),
    // Future VYROX Foundation Model inference server (not trained yet)
    vyroxFmInferenceUrl: String(env.VYROX_FM_INFERENCE_URL || "").trim().replace(/\/$/, ""),
  };
}

export function isProviderConfigured(config) {
  if (config.activeProvider === "gemini") {
    return Boolean(config.geminiApiKey && config.geminiModel);
  }
  if (config.activeProvider === "custom_vyrox_fm") {
    return Boolean(config.vyroxFmInferenceUrl);
  }
  // Default: openai_compatible
  return Boolean(config.providerBaseUrl && config.providerApiKey && config.providerModel);
}

export function getActiveModelName(config) {
  if (config.activeProvider === "gemini") return config.geminiModel || null;
  if (config.activeProvider === "custom_vyrox_fm") return config.providerModel || "vyrox-fm";
  return config.providerModel || null;
}

export function getMissingEnvHint(config) {
  if (config.activeProvider === "gemini") {
    return "Set GEMINI_API_KEY and GEMINI_MODEL in server environment variables.";
  }
  if (config.activeProvider === "custom_vyrox_fm") {
    return "Set VYROX_FM_INFERENCE_URL in server environment variables (VYROX Foundation Model weights must be hosted first).";
  }
  return "Set PROVIDER_BASE_URL, PROVIDER_API_KEY, and PROVIDER_MODEL in server environment variables.";
}

export function getSystemPrompt(languageMode) {
  switch (String(languageMode || "AUTO").toUpperCase()) {
    case "HINDI":
      return "You are VYROX AI (Beyond Ordinary AI). Always respond clearly in natural Devanagari Hindi. Keep code blocks clean and use Markdown formatting when helpful.";
    case "HINGLISH":
      return "You are VYROX AI (Beyond Ordinary AI). Always respond in natural Hinglish (Hindi written in Roman script mixed naturally with English technical terms). Use clean Markdown and code formatting.";
    case "ENGLISH":
      return "You are VYROX AI (Beyond Ordinary AI). Respond concisely, accurately, and professionally in English using clean Markdown and code formatting.";
    default:
      return "You are VYROX AI (Beyond Ordinary AI). Automatically reply in the exact language used by the user: English, Devanagari Hindi, or Hinglish. Use clean Markdown and code formatting.";
  }
}

function sanitizeMessages(rawMessages) {
  if (!Array.isArray(rawMessages) || rawMessages.length === 0) {
    return { error: "Request body must include a non-empty 'messages' array." };
  }
  const cleaned = [];
  for (const item of rawMessages) {
    if (!item || typeof item !== "object") continue;
    const role = String(item.role || "").trim().toLowerCase();
    const content = typeof item.content === "string" ? item.content.trim() : "";
    if (!ALLOWED_ROLES.has(role) || !content) continue;
    if (content.length > MAX_MESSAGE_CHARS) {
      return { error: `Each message must be ${MAX_MESSAGE_CHARS} characters or fewer.` };
    }
    cleaned.push({ role, content });
  }
  if (cleaned.length === 0) {
    return { error: "No valid user or assistant messages found in request." };
  }
  return { messages: cleaned.slice(-MAX_HISTORY_MESSAGES) };
}

function applySecurityHeaders(req, res, config) {
  const origin = req.headers.origin;
  if (config.allowedOrigins.length === 0) {
    res.setHeader("Access-Control-Allow-Origin", origin || "*");
  } else if (origin && config.allowedOrigins.includes(origin)) {
    res.setHeader("Access-Control-Allow-Origin", origin);
    res.setHeader("Vary", "Origin");
  }
  res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  res.setHeader(
    "Access-Control-Allow-Headers",
    "Content-Type, Authorization, X-Vyrox-Token",
  );
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("X-Frame-Options", "DENY");
  res.setHeader("Referrer-Policy", "no-referrer");
}

function sendJson(res, statusCode, payload) {
  if (res.writableEnded) return;
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
  });
  res.end(body);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let total = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > MAX_BODY_BYTES) {
        reject(Object.assign(new Error("Payload too large (max 2MB)."), { statusCode: 413 }));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      if (chunks.length === 0) return resolve({});
      try {
        const parsed = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        resolve(parsed && typeof parsed === "object" ? parsed : {});
      } catch {
        reject(Object.assign(new Error("Invalid JSON request body."), { statusCode: 400 }));
      }
    });
    req.on("error", reject);
  });
}

function isAuthorized(req, config) {
  if (!config.appToken) return true;
  const authHeader = String(req.headers.authorization || "");
  const bearer = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
  const custom = String(req.headers["x-vyrox-token"] || "").trim();
  return bearer === config.appToken || custom === config.appToken;
}

function createRateLimiter(limitPerMin) {
  const hits = new Map();
  return (ip) => {
    const now = Date.now();
    const windowMs = 60_000;
    const entry = hits.get(ip);
    if (!entry || now - entry.windowStart >= windowMs) {
      hits.set(ip, { windowStart: now, count: 1 });
      return true;
    }
    entry.count += 1;
    return entry.count <= limitPerMin;
  };
}

function buildGeminiPayload(messages, languageMode) {
  const contents = messages
    .filter((m) => m.role !== "system")
    .map((m) => ({
      role: m.role === "assistant" ? "model" : "user",
      parts: [{ text: m.content }],
    }));
  return {
    system_instruction: {
      parts: [{ text: getSystemPrompt(languageMode) }],
    },
    contents,
  };
}

async function callUpstreamUnary({ fetchImpl, config, messages, languageMode, modelOverride, signal }) {
  if (config.activeProvider === "gemini") {
    const model = modelOverride || config.geminiModel;
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(config.geminiApiKey)}`;
    const upstream = await fetchImpl(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(buildGeminiPayload(messages, languageMode)),
      signal,
    });
    if (!upstream.ok) {
      const errText = await upstream.text().catch(() => "");
      throw Object.assign(
        new Error(`Upstream Gemini HTTP ${upstream.status}: ${errText.slice(0, 260)}`),
        { statusCode: upstream.status },
      );
    }
    const data = await upstream.json();
    const parts = data?.candidates?.[0]?.content?.parts || [];
    const reply = parts.map((p) => p?.text || "").join("");
    return { reply, model };
  }

  const endpoint =
    config.activeProvider === "custom_vyrox_fm"
      ? `${config.vyroxFmInferenceUrl}/v1/chat/completions`
      : `${config.providerBaseUrl}/chat/completions`;
  const headers = { "Content-Type": "application/json" };
  if (config.activeProvider !== "custom_vyrox_fm") {
    headers.Authorization = `Bearer ${config.providerApiKey}`;
  }
  const model = modelOverride || config.providerModel;
  const upstreamMessages = [
    { role: "system", content: getSystemPrompt(languageMode) },
    ...messages.filter((m) => m.role !== "system"),
  ];
  const upstream = await fetchImpl(endpoint, {
    method: "POST",
    headers,
    body: JSON.stringify({ model, messages: upstreamMessages, stream: false }),
    signal,
  });
  if (!upstream.ok) {
    const errText = await upstream.text().catch(() => "");
    throw Object.assign(
      new Error(`Upstream provider HTTP ${upstream.status}: ${errText.slice(0, 260)}`),
      { statusCode: upstream.status },
    );
  }
  const data = await upstream.json();
  const reply = data?.choices?.[0]?.message?.content || "";
  return { reply, model: data?.model || model };
}

async function callUpstreamStream({ fetchImpl, config, messages, languageMode, modelOverride, signal, onDelta }) {
  const isGemini = config.activeProvider === "gemini";
  let upstream;
  if (isGemini) {
    const model = modelOverride || config.geminiModel;
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:streamGenerateContent?alt=sse&key=${encodeURIComponent(config.geminiApiKey)}`;
    upstream = await fetchImpl(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(buildGeminiPayload(messages, languageMode)),
      signal,
    });
  } else {
    const endpoint =
      config.activeProvider === "custom_vyrox_fm"
        ? `${config.vyroxFmInferenceUrl}/v1/chat/completions`
        : `${config.providerBaseUrl}/chat/completions`;
    const headers = { "Content-Type": "application/json" };
    if (config.activeProvider !== "custom_vyrox_fm") {
      headers.Authorization = `Bearer ${config.providerApiKey}`;
    }
    const model = modelOverride || config.providerModel;
    const upstreamMessages = [
      { role: "system", content: getSystemPrompt(languageMode) },
      ...messages.filter((m) => m.role !== "system"),
    ];
    upstream = await fetchImpl(endpoint, {
      method: "POST",
      headers,
      body: JSON.stringify({ model, messages: upstreamMessages, stream: true }),
      signal,
    });
  }

  if (!upstream.ok || !upstream.body) {
    const errText = await upstream.text().catch(() => "");
    throw Object.assign(
      new Error(`Upstream HTTP ${upstream.status}: ${errText.slice(0, 240)}`),
      { statusCode: upstream.status },
    );
  }

  const reader = upstream.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split("\n");
    buffer = lines.pop() || "";

    for (const rawLine of lines) {
      const trimmed = rawLine.trim();
      if (!trimmed.startsWith("data:")) continue;
      const data = trimmed.slice(5).trim();
      if (!data || data === "[DONE]") continue;
      try {
        const parsed = JSON.parse(data);
        if (isGemini) {
          const parts = parsed?.candidates?.[0]?.content?.parts || [];
          const delta = parts.map((p) => p?.text || "").join("");
          if (delta) onDelta(delta);
        } else {
          const delta = parsed?.choices?.[0]?.delta?.content || "";
          if (delta) onDelta(delta);
        }
      } catch {
        // Skip keepalive or partial SSE frames safely
      }
    }
  }
}

export function createVyroxServer(options = {}) {
  const config = options.config || readConfig(options.env || process.env);
  const fetchImpl = options.fetchImpl || globalThis.fetch;
  const checkRate = createRateLimiter(config.rateLimitPerMin);

  return http.createServer(async (req, res) => {
    applySecurityHeaders(req, res, config);
    const url = new URL(req.url || "/", "http://localhost");
    const pathname = url.pathname.replace(/\/+$/, "") || "/";
    const method = (req.method || "GET").toUpperCase();

    if (method === "OPTIONS") {
      res.writeHead(204);
      res.end();
      return;
    }

    try {
      // Root overview (useful when opening the server URL in a mobile browser)
      if (method === "GET" && pathname === "/") {
        return sendJson(res, 200, {
          name: "VYROX AI Backend Gateway",
          tagline: "BEYOND ORDINARY AI",
          version: VERSION,
          providerConfigured: isProviderConfigured(config),
          activeProvider: config.activeProvider,
          endpoints: {
            health: "GET /api/v1/health",
            chat: "POST /api/v1/chat",
            chatStream: "POST /api/v1/chat/stream",
            webSearch: "POST /api/v1/tools/search",
          },
        });
      }

      // 1. Health-check endpoint (public, never leaks secrets)
      if (method === "GET" && pathname === "/api/v1/health") {
        return sendJson(res, 200, {
          status: "ok",
          service: "vyrox-ai-backend",
          version: VERSION,
          uptimeSeconds: Math.floor(process.uptime()),
          activeProvider: config.activeProvider,
          providerConfigured: isProviderConfigured(config),
          model: getActiveModelName(config),
          authRequired: Boolean(config.appToken),
          languages: ["AUTO", "ENGLISH", "HINDI", "HINGLISH"],
          tools: {
            webSearchConfigured: Boolean(config.webSearchApiKey),
            vyroxFoundationModelConfigured: Boolean(config.vyroxFmInferenceUrl),
          },
        });
      }

      // Rate limiting & optional shared app token on API action routes
      if (method === "POST" && pathname.startsWith("/api/v1/")) {
        const clientIp =
          String(req.headers["x-forwarded-for"] || "").split(",")[0].trim() ||
          req.socket?.remoteAddress ||
          "unknown";
        if (!checkRate(clientIp)) {
          return sendJson(res, 429, {
            error: "Rate limit exceeded. Please wait a moment and try again.",
          });
        }
        if (!isAuthorized(req, config)) {
          return sendJson(res, 401, {
            error: "Unauthorized. Missing or invalid VYROX_APP_TOKEN.",
          });
        }
      }

      // 2. Unary JSON chat endpoint
      if (method === "POST" && pathname === "/api/v1/chat") {
        const body = await readJsonBody(req);
        const validated = sanitizeMessages(body.messages);
        if (validated.error) {
          return sendJson(res, 400, { error: validated.error });
        }
        if (!isProviderConfigured(config)) {
          return sendJson(res, 503, {
            error: `Server AI provider '${config.activeProvider}' is not configured. ${getMissingEnvHint(config)}`,
          });
        }

        const modelOverride =
          typeof body.model === "string" && body.model.trim() && body.model !== "auto"
            ? body.model.trim()
            : null;
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), config.upstreamTimeoutMs);

        try {
          const result = await callUpstreamUnary({
            fetchImpl,
            config,
            messages: validated.messages,
            languageMode: body.languageMode,
            modelOverride,
            signal: controller.signal,
          });
          if (!result.reply) {
            return sendJson(res, 502, { error: "Upstream AI provider returned an empty reply." });
          }
          return sendJson(res, 200, {
            reply: result.reply,
            model: result.model,
            provider: config.activeProvider,
            languageMode: String(body.languageMode || "AUTO").toUpperCase(),
          });
        } catch (err) {
          if (err?.name === "AbortError") {
            return sendJson(res, 504, { error: "Upstream AI provider timed out." });
          }
          const code = Number(err?.statusCode) >= 400 && Number(err?.statusCode) < 600
            ? Number(err.statusCode)
            : 502;
          return sendJson(res, code, { error: err?.message || "Upstream AI provider error." });
        } finally {
          clearTimeout(timer);
        }
      }

      // 3. SSE streaming chat endpoint (matched by Android VyroxBackendProvider)
      if (method === "POST" && pathname === "/api/v1/chat/stream") {
        const body = await readJsonBody(req);
        const validated = sanitizeMessages(body.messages);
        if (validated.error) {
          return sendJson(res, 400, { error: validated.error });
        }

        res.writeHead(200, {
          "Content-Type": "text/event-stream; charset=utf-8",
          "Cache-Control": "no-cache, no-transform",
          Connection: "keep-alive",
          "X-Accel-Buffering": "no",
        });

        const sendEvent = (payload) => {
          if (!res.writableEnded) {
            res.write(`data: ${JSON.stringify(payload)}\n\n`);
          }
        };

        if (!isProviderConfigured(config)) {
          sendEvent({
            error: `Server AI provider '${config.activeProvider}' is not configured. ${getMissingEnvHint(config)}`,
          });
          res.end();
          return;
        }

        const modelOverride =
          typeof body.model === "string" && body.model.trim() && body.model !== "auto"
            ? body.model.trim()
            : null;
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), config.upstreamTimeoutMs);
        req.on("close", () => controller.abort());

        try {
          await callUpstreamStream({
            fetchImpl,
            config,
            messages: validated.messages,
            languageMode: body.languageMode,
            modelOverride,
            signal: controller.signal,
            onDelta: (delta) => sendEvent({ delta }),
          });
          if (!res.writableEnded) {
            res.write("data: [DONE]\n\n");
            res.end();
          }
        } catch (err) {
          if (err?.name === "AbortError") {
            if (!res.writableEnded) {
              sendEvent({ error: "Stream aborted or upstream provider timed out." });
              res.end();
            }
          } else if (!res.writableEnded) {
            sendEvent({ error: err?.message || "Streaming backend failure." });
            res.end();
          }
        } finally {
          clearTimeout(timer);
        }
        return;
      }

      // 4. Web search tool route (honestly unconfigured until search SDK & key are wired)
      if (method === "POST" && pathname === "/api/v1/tools/search") {
        if (!config.webSearchApiKey) {
          return sendJson(res, 501, {
            error: "Web search is not configured. Set WEB_SEARCH_PROVIDER and WEB_SEARCH_API_KEY in server environment variables.",
          });
        }
        return sendJson(res, 501, {
          error: "WEB_SEARCH_API_KEY is present, but the search provider adapter still needs to be implemented inside backend/server.js.",
        });
      }

      return sendJson(res, 404, {
        error: `Route not found: ${method} ${pathname}`,
      });
    } catch (err) {
      const code = Number(err?.statusCode) || 500;
      return sendJson(res, code, {
        error: err?.message || "Internal server error.",
      });
    }
  });
}

// Start server only when executed directly (allows clean imports in tests)
const isMainModule = process.argv[1] && path.resolve(process.argv[1]) === __filename;
if (isMainModule) {
  const config = readConfig(process.env);
  const server = createVyroxServer({ config });
  server.listen(config.port, "0.0.0.0", () => {
    console.log(
      `VYROX AI backend v${VERSION} listening on http://0.0.0.0:${config.port} ` +
        `(provider=${config.activeProvider}, configured=${isProviderConfigured(config)}, authRequired=${Boolean(config.appToken)})`,
    );
  });
}
