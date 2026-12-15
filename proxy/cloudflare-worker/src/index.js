const GEMINI_MODEL = "gemini-3.5-flash-lite";
const GEMINI_ENDPOINT = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent`;

const MAX_REQUEST_BODY_BYTES = 900 * 1024;
const MAX_IMAGE_BASE64_CHARS = 800 * 1024;
const UPSTREAM_TIMEOUT_MS = 22_000;

const BASE_PROMPT =
  "Describe this camera image in no more than two short sentences. " +
  "Mention prominent visible objects and their approximate positions (left, center, or right), " +
  "and note obvious obstacles or road hazards. Only state what is clearly visible. Do not identify " +
  "people, infer personal traits or emotions, or claim that a route is safe.";

const LANGUAGE_NAMES = {
  en: "English",
  hi: "Hindi",
  mr: "Marathi",
};

function jsonResponse(payload, status = 200) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

function isLikelyBase64(value) {
  if (typeof value !== "string" || value.length === 0 || value.length > MAX_IMAGE_BASE64_CHARS) {
    return false;
  }
  return /^[A-Za-z0-9+/]+={0,2}$/.test(value);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname !== "/describe") {
      return jsonResponse({ error: "Not found" }, 404);
    }
    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }
    if (!env.GEMINI_API_KEY || !env.GEMINI_API_KEY.trim()) {
      return jsonResponse({ error: "Server API key is not configured" }, 503);
    }

    const clientIp = request.headers.get("cf-connecting-ip") || "unknown";
    if (env.IP_RATE_LIMITER) {
      const ipLimit = await env.IP_RATE_LIMITER.limit({ key: clientIp });
      if (!ipLimit.success) {
        return jsonResponse({ error: "Too many requests. Please wait a moment and try again." }, 429);
      }
    }
    if (env.GLOBAL_RATE_LIMITER) {
      const globalLimit = await env.GLOBAL_RATE_LIMITER.limit({ key: "global" });
      if (!globalLimit.success) {
        return jsonResponse({ error: "Service busy. Please try again shortly." }, 429);
      }
    }

    const contentLength = Number(request.headers.get("content-length") || "0");
    if (contentLength > MAX_REQUEST_BODY_BYTES) {
      return jsonResponse({ error: "Image payload is too large" }, 413);
    }

    let rawBody;
    try {
      rawBody = await request.text();
    } catch {
      return jsonResponse({ error: "Invalid request body" }, 400);
    }
    if (rawBody.length > MAX_REQUEST_BODY_BYTES) {
      return jsonResponse({ error: "Image payload is too large" }, 413);
    }

    let body;
    try {
      body = JSON.parse(rawBody);
    } catch {
      return jsonResponse({ error: "Invalid JSON payload" }, 400);
    }

    const mimeType = body?.mimeType;
    const language = body?.language || "en";
    const imageBase64 = body?.imageBase64;

    if (mimeType !== "image/jpeg") {
      return jsonResponse({ error: "Unsupported image format" }, 400);
    }
    const languageName = LANGUAGE_NAMES[language];
    if (!languageName) {
      return jsonResponse({ error: "Unsupported language" }, 400);
    }
    if (!isLikelyBase64(imageBase64)) {
      return jsonResponse({ error: "Invalid or oversized image data" }, 400);
    }

    const geminiPayload = {
      systemInstruction: {
        parts: [{ text: BASE_PROMPT }],
      },
      contents: [
        {
          parts: [
            { text: `Describe this camera view. Respond in ${languageName}.` },
            {
              inlineData: {
                mimeType: "image/jpeg",
                data: imageBase64,
              },
            },
          ],
        },
      ],
      generationConfig: {
        temperature: 0.2,
        thinkingConfig: { thinkingLevel: "minimal" },
        maxOutputTokens: 120,
      },
    };

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), UPSTREAM_TIMEOUT_MS);

    try {
      const upstream = await fetch(GEMINI_ENDPOINT, {
        method: "POST",
        headers: {
          "Content-Type": "application/json; charset=utf-8",
          "x-goog-api-key": env.GEMINI_API_KEY.trim(),
        },
        body: JSON.stringify(geminiPayload),
        signal: controller.signal,
      });

      if (!upstream.ok) {
        if (upstream.status === 429) {
          return jsonResponse({ error: "Gemini quota reached. Please try again later." }, 429);
        }
        if (upstream.status >= 500) {
          return jsonResponse({ error: "Gemini is temporarily unavailable." }, 502);
        }
        return jsonResponse({ error: "Gemini request could not be processed." }, 502);
      }

      const data = await upstream.json();
      const candidate = data?.candidates?.[0];
      const finishReason = candidate?.finishReason;
      if (finishReason === "SAFETY" || finishReason === "RECITATION" || finishReason === "BLOCKLIST") {
        return jsonResponse({ error: "Gemini could not describe this image due to safety filters." }, 422);
      }

      const parts = candidate?.content?.parts || [];
      let text = parts
        .map((p) => (typeof p?.text === "string" ? p.text.trim() : ""))
        .filter(Boolean)
        .join(" ")
        .replace(/\s+/g, " ")
        .trim();

      if (!text) {
        return jsonResponse({ error: "Gemini returned no scene description." }, 422);
      }
      if (text.length > 600) {
        text = text.slice(0, 597).trim() + "…";
      }

      return jsonResponse({ description: text }, 200);
    } catch (err) {
      if (err?.name === "AbortError") {
        return jsonResponse({ error: "Gemini timed out." }, 504);
      }
      return jsonResponse({ error: "Upstream request failed." }, 502);
    } finally {
      clearTimeout(timer);
    }
  },
};
