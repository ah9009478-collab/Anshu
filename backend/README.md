# VYROX AI Backend Gateway (Zero-Dependency Node 20+)

Production-ready, server-side API gateway for **VYROX AI**. Keeps all AI keys strictly on the server — never inside the Android APK.

## Endpoints
- `GET /` — Service overview JSON.
- `GET /api/v1/health` — Live health check (uptime, active provider, `providerConfigured`, auth flag — never exposes secrets).
- `POST /api/v1/chat` — Unary JSON chat endpoint supporting `AUTO`, `ENGLISH`, `HINDI`, and `HINGLISH`.
- `POST /api/v1/chat/stream` — Server-Sent Events (SSE) streaming endpoint matched by Android `VyroxBackendProvider.kt` (cancels upstream fetch on client disconnect).
- `POST /api/v1/tools/search` — Web search placeholder (returns HTTP 501 until implemented).

## Run & Test Locally (No `npm install` needed)
```bash
cd backend
cp .env.example .env
# Add your server-side provider credentials to .env
node server.js
# Run automated backend integration tests:
node --test server.test.js
```

## Free Deployment Options (No Credit Card / Paid Plan Required)
1. **Render (Free Web Service)** — Recommended from mobile:
   - Push this project to GitHub.
   - Sign in to [render.com](https://render.com) in your mobile browser → **New +** → **Web Service** (or **Blueprint** using `backend/render.yaml`).
   - Select your repo, set **Root Directory** to `backend`, **Start Command** to `node server.js`, plan **Free**.
   - Add environment variables from `backend/.env.example` (e.g., a free-tier Groq / OpenRouter / Gemini key on the server).
   - Deploy and copy the generated HTTPS URL (`https://...onrender.com`). *(Note: Render free tier sleeps after inactivity and wakes on first request.)*
2. **Koyeb (Free Starter Instance)** — Deploy from GitHub using `backend/Dockerfile`, set the same env vars, copy your HTTPS URL.
3. **Hugging Face Spaces (Free Docker Space)** — Create a Docker Space using `backend/Dockerfile`, set port `8080`, add secrets in Space Settings.
4. **Local Testing on Termux / PC** — Run `node server.js` locally; expose temporarily with Cloudflare Tunnel (`cloudflared tunnel`) if testing from another device.

## Connect From Your Mobile App
1. Open **VYROX AI** on Android → **Models** tab.
2. Paste your deployed HTTPS base URL into **Server Base URL**.
3. (Optional) If you set `VYROX_APP_TOKEN` on your server, enter the same token in **App Token (optional)** — this is a gateway access token, **not** an AI provider API key.
4. Tap **Save & Check /health**.
5. Once `/health` reports **`providerConfigured: true`**, select **VYROX Secure Backend API** and chat in **Chat** tab!
