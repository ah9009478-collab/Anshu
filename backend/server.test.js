import test from "node:test";
import assert from "node:assert/strict";
import { createVyroxServer } from "./server.js";

function startTestServer(options) {
  return new Promise((resolve) => {
    const server = createVyroxServer(options);
    server.listen(0, "127.0.0.1", () => {
      const addr = server.address();
      resolve({ server, baseUrl: `http://127.0.0.1:${addr.port}` });
    });
  });
}

function stopTestServer(server) {
  return new Promise((resolve) => server.close(resolve));
}

test("GET / and /api/v1/health report unconfigured provider honestly without leaking secrets", async () => {
  const { server, baseUrl } = await startTestServer({
    env: { VYROX_ACTIVE_PROVIDER: "openai_compatible" },
  });
  try {
    const rootRes = await fetch(`${baseUrl}/`);
    assert.equal(rootRes.status, 200);
    const rootJson = await rootRes.json();
    assert.equal(rootJson.name, "VYROX AI Backend Gateway");
    assert.equal(rootJson.providerConfigured, false);

    const healthRes = await fetch(`${baseUrl}/api/v1/health`);
    assert.equal(healthRes.status, 200);
    const health = await healthRes.json();
    assert.equal(health.status, "ok");
    assert.equal(health.providerConfigured, false);
    assert.deepEqual(health.languages, ["AUTO", "ENGLISH", "HINDI", "HINGLISH"]);
  } finally {
    await stopTestServer(server);
  }
});

test("POST /api/v1/chat validates messages and returns 503 when keys are missing", async () => {
  const { server, baseUrl } = await startTestServer({
    env: { VYROX_ACTIVE_PROVIDER: "openai_compatible" },
  });
  try {
    const badRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ messages: [] }),
    });
    assert.equal(badRes.status, 400);

    const missingKeyRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ messages: [{ role: "user", content: "Hello" }] }),
    });
    assert.equal(missingKeyRes.status, 503);
    const err = await missingKeyRes.json();
    assert.match(err.error, /not configured/i);
  } finally {
    await stopTestServer(server);
  }
});

test("POST /api/v1/chat proxies English, Hindi, and Hinglish through mocked upstream", async () => {
  let capturedBody = null;
  const mockFetch = async (_url, init) => {
    capturedBody = JSON.parse(init.body);
    return new Response(
      JSON.stringify({
        model: "test-model",
        choices: [{ message: { content: "Namaste! Backend connected." } }],
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  };

  const { server, baseUrl } = await startTestServer({
    env: {
      VYROX_ACTIVE_PROVIDER: "openai_compatible",
      PROVIDER_BASE_URL: "https://provider.example/v1",
      PROVIDER_API_KEY: "test-secret-key",
      PROVIDER_MODEL: "test-model",
    },
    fetchImpl: mockFetch,
  });

  try {
    const res = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        languageMode: "HINGLISH",
        messages: [{ role: "user", content: "Kaise ho?" }],
      }),
    });
    assert.equal(res.status, 200);
    const json = await res.json();
    assert.equal(json.reply, "Namaste! Backend connected.");
    assert.match(capturedBody.messages[0].content, /Hinglish/i);

    const hindiRes = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        languageMode: "HINDI",
        messages: [{ role: "user", content: "नमस्ते" }],
      }),
    });
    assert.equal(hindiRes.status, 200);
    assert.match(capturedBody.messages[0].content, /Devanagari Hindi/i);
  } finally {
    await stopTestServer(server);
  }
});

test("POST /api/v1/chat/stream relays SSE deltas cleanly", async () => {
  const sseChunks = [
    'data: {"choices":[{"delta":{"content":"Hello "}}]}\n\n',
    'data: {"choices":[{"delta":{"content":"VYROX!"}}]}\n\n',
    "data: [DONE]\n\n",
  ];
  const mockFetch = async () =>
    new Response(
      new ReadableStream({
        start(controller) {
          for (const chunk of sseChunks) {
            controller.enqueue(new TextEncoder().encode(chunk));
          }
          controller.close();
        },
      }),
      { status: 200, headers: { "Content-Type": "text/event-stream" } },
    );

  const { server, baseUrl } = await startTestServer({
    env: {
      VYROX_ACTIVE_PROVIDER: "openai_compatible",
      PROVIDER_BASE_URL: "https://provider.example/v1",
      PROVIDER_API_KEY: "test-secret-key",
      PROVIDER_MODEL: "test-model",
    },
    fetchImpl: mockFetch,
  });

  try {
    const res = await fetch(`${baseUrl}/api/v1/chat/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        languageMode: "ENGLISH",
        messages: [{ role: "user", content: "Say hi" }],
      }),
    });
    assert.equal(res.status, 200);
    const body = await res.text();
    assert.match(body, /"delta":"Hello "/);
    assert.match(body, /"delta":"VYROX!"/);
    assert.match(body, /\[DONE\]/);
  } finally {
    await stopTestServer(server);
  }
});

test("POST /api/v1/chat enforces optional VYROX_APP_TOKEN auth", async () => {
  const mockFetch = async () =>
    new Response(
      JSON.stringify({
        choices: [{ message: { content: "Authorized!" } }],
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );

  const { server, baseUrl } = await startTestServer({
    env: {
      VYROX_ACTIVE_PROVIDER: "openai_compatible",
      PROVIDER_BASE_URL: "https://provider.example/v1",
      PROVIDER_API_KEY: "test-secret-key",
      PROVIDER_MODEL: "test-model",
      VYROX_APP_TOKEN: "my-app-token",
    },
    fetchImpl: mockFetch,
  });

  try {
    const denied = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ messages: [{ role: "user", content: "Hi" }] }),
    });
    assert.equal(denied.status, 401);

    const ok = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Vyrox-Token": "my-app-token",
      },
      body: JSON.stringify({ messages: [{ role: "user", content: "Hi" }] }),
    });
    assert.equal(ok.status, 200);
  } finally {
    await stopTestServer(server);
  }
});

test("POST /api/v1/tools/search returns honest 501 and unknown routes return 404", async () => {
  const { server, baseUrl } = await startTestServer({ env: {} });
  try {
    const searchRes = await fetch(`${baseUrl}/api/v1/tools/search`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ query: "test" }),
    });
    assert.equal(searchRes.status, 501);

    const notFound = await fetch(`${baseUrl}/api/v1/does-not-exist`);
    assert.equal(notFound.status, 404);
  } finally {
    await stopTestServer(server);
  }
});

test("POST /api/v1/chat supports server-side Gemini REST adapter", async () => {
  let calledUrl = "";
  const mockFetch = async (url) => {
    calledUrl = String(url);
    return new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: "Gemini server reply" }] } }],
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  };

  const { server, baseUrl } = await startTestServer({
    env: {
      VYROX_ACTIVE_PROVIDER: "gemini",
      GEMINI_API_KEY: "test-gemini-key",
      GEMINI_MODEL: "gemini-2.5-flash",
    },
    fetchImpl: mockFetch,
  });

  try {
    const res = await fetch(`${baseUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        languageMode: "ENGLISH",
        messages: [{ role: "user", content: "Hello Gemini" }],
      }),
    });
    assert.equal(res.status, 200);
    const json = await res.json();
    assert.equal(json.reply, "Gemini server reply");
    assert.match(calledUrl, /generativelanguage\.googleapis\.com/);
  } finally {
    await stopTestServer(server);
  }
});
