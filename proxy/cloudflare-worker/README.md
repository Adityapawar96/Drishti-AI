# Drishti AI — Cloudflare Worker Proxy

Keeps your `GEMINI_API_KEY` on Cloudflare's servers (never inside the APK) while letting any sideloaded Android phone use Gemini scene descriptions.

## Security Guardrails Enforced Server-Side
- Secret `GEMINI_API_KEY` stored only via `wrangler secret put`
- Hardcoded accessibility prompt, model (`gemini-3.5-flash-lite`), `temperature: 0.2`, and `maxOutputTokens: 120` (callers cannot run arbitrary prompts)
- Strictly accepts `POST /describe` with JPEG images <= ~600 KB binary (`800 KB` base64) and language `en` / `hi` / `mr`
- Rate limits via Cloudflare Workers Rate Limiting bindings: max **8 requests / 60s per IP** and **60 requests / 60s global**

## Setup & Deploy (takes ~2 minutes)
Requires Node.js (18+) and a free Cloudflare account.

1. Open PowerShell in this folder:
   ```powershell
   cd E:\DrishtiKotlin\DrishtiJava\proxy\cloudflare-worker
   ```
2. Log in to Cloudflare (opens browser once):
   ```powershell
   npx wrangler login
   ```
3. Store your **new** Gemini API key from Google AI Studio as a Cloudflare Secret:
   ```powershell
   npx wrangler secret put GEMINI_API_KEY
   ```
4. Deploy the Worker:
   ```powershell
   npx wrangler deploy
   ```
   Copy the deployed URL shown at the end, e.g.:  
   `https://drishti-gemini-proxy.<your-subdomain>.workers.dev`

5. Add your endpoint `/describe` to `E:\DrishtiKotlin\DrishtiJava\local.properties`:
   ```properties
   geminiProxyUrl=https://drishti-gemini-proxy.<your-subdomain>.workers.dev/describe
   ```
6. Build the signed release APK:
   ```powershell
   cd E:\DrishtiKotlin\DrishtiJava
   .\gradlew.bat assembleRelease --offline --no-daemon
   ```
   Share `app\build\outputs\apk\release\app-release.apk`.
