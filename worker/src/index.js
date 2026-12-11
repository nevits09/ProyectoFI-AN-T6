export default {
  async fetch(request, env) {
    if (request.method !== "POST") {
      return new Response("Method Not Allowed", { status: 405 });
    }

    const secret = request.headers.get("X-Worker-Secret");
    if (secret !== env.WORKER_SECRET_KEY) {
      return new Response("Unauthorized", { status: 401 });
    }

    const { to, subject, html } = await request.json();
    const destinatario = env.OVERRIDE_EMAIL_TO || to;

    const res = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${env.RESEND_API_KEY}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        from: "Notificaciones <onboarding@resend.dev>",
        to: [destinatario],
        subject,
        html
      })
    });

    const data = await res.text();
    return new Response(data, { status: res.status });
  }
};
