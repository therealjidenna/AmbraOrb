// Ambra Orb backend (Cloudflare Worker).
// Needs: a Workers AI binding named AI, and a secret named APP_TOKEN (20+ characters).
const MODEL = "@cf/meta/llama-3.3-70b-instruct-fp8-fast";
const MAX_MESSAGES = 40;
const MAX_CHARS_PER_MESSAGE = 4000;
const MAX_TOTAL_CHARS = 24000;

const systemPrompt = () =>
  "You are Ambra, a friendly, concise AI assistant in a floating orb on an Android phone. " +
  "Answer in plain text without Markdown. Help with questions and break tasks into clear steps. " +
  "You cannot yet open apps, set alarms, hear, or see the screen; never claim you did. " +
  "If you are unsure or lack live information, say so. Today is " +
  new Date().toISOString().slice(0, 10) + " (UTC).";

const json = (status, body) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json" },
  });

async function authorised(request, env) {
  const secret = env.APP_TOKEN || "";
  if (secret.length < 20) return false;
  const digest = (value) =>
    crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  const [a, b] = await Promise.all([
    digest(request.headers.get("authorization") || ""),
    digest("Bearer " + secret),
  ]);
  const x = new Uint8Array(a);
  const y = new Uint8Array(b);
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
  return diff === 0;
}

function validMessages(messages) {
  if (!Array.isArray(messages) || !messages.length || messages.length > MAX_MESSAGES) return false;
  let total = 0;
  for (const m of messages) {
    if (!m || (m.role !== "user" && m.role !== "assistant")) return false;
    if (typeof m.content !== "string" || !m.content || m.content.length > MAX_CHARS_PER_MESSAGE) return false;
    total += m.content.length;
  }
  return total <= MAX_TOTAL_CHARS;
}

// Turns the model's event stream into: data: {"t":"text"} ... data: [DONE]
function simplify(upstream) {
  const decoder = new TextDecoder();
  const encoder = new TextEncoder();
  let buffer = "";
  const handle = (line, controller) => {
    if (!line.startsWith("data:")) return;
    const data = line.slice(5).trim();
    if (data === "[DONE]") {
      controller.enqueue(encoder.encode("data: [DONE]\n\n"));
      return;
    }
    try {
      const chunk = JSON.parse(data);
      const text = chunk.response ?? chunk.choices?.[0]?.delta?.content;
      if (text !== undefined && text !== null && text !== "") {
        controller.enqueue(encoder.encode("data: " + JSON.stringify({ t: String(text) }) + "\n\n"));
      }
    } catch {
      // Ignore lines that are not JSON.
    }
  };
  return upstream.pipeThrough(
    new TransformStream({
      transform(bytes, controller) {
        buffer += decoder.decode(bytes, { stream: true });
        const lines = buffer.split("\n");
        buffer = lines.pop();
        for (const line of lines) handle(line, controller);
      },
      flush(controller) {
        if (buffer) handle(buffer, controller);
      },
    })
  );
}

export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (!(await authorised(request, env))) return json(401, { error: "unauthorised" });

    if (request.method === "GET" && path === "/v1/health") return json(200, { ok: !!env.AI });
    if (request.method !== "POST" || path !== "/v1/chat") return json(404, { error: "not found" });

    let body;
    try {
      body = await request.json();
    } catch {
      return json(400, { error: "bad json" });
    }
    if (!validMessages(body?.messages)) return json(400, { error: "bad messages" });

    try {
      const stream = await env.AI.run(MODEL, {
        messages: [
          { role: "system", content: systemPrompt() },
          ...body.messages.map(({ role, content }) => ({ role, content })),
        ],
        stream: true,
        max_tokens: 1024,
      });
      return new Response(simplify(stream), {
        headers: { "content-type": "text/event-stream", "cache-control": "no-store" },
      });
    } catch (error) {
      const quota = /4006|neurons|quota|429/i.test(String(error?.message));
      return json(quota ? 429 : 502, { error: quota ? "daily limit" : "model unavailable" });
    }
  },
};
