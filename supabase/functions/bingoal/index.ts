// Bingoal API. HTTP and the database live here; every game rule comes from the shared Kotlin code
// (:core compiled to JS, copied into ./core by `./gradlew :core:syncEdgeCore`), so the server
// judges results exactly the way the phones do. Routes and JSON match the app protocol (Protocol.kt).
import { Hono } from "npm:hono@4.13.18";
import { createClient } from "npm:@supabase/supabase-js@2.119.0";
import { judgeJson, leaderboardJson, validateRoomJson } from "./core/Bingoal-core.mjs";

const db = createClient(Deno.env.get("SUPABASE_URL")!, JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS")!).default, {
  auth: { persistSession: false },
});
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I to misread
const now = () => Math.floor(Date.now() / 1000);

class HttpError extends Error {
  constructor(readonly status: number, message = "") {
    super(message);
  }
}

type RoomRow = {
  code: string;
  name: string;
  line_bonus: number;
  missions: unknown[];
  master_key: string;
  closed_at: number | null;
  started_at: number | null;
  demo: boolean;
};

const app = new Hono().basePath("/bingoal");

app.onError((e, c) => {
  if (e instanceof HttpError) return c.text(e.message, e.status as 400);
  console.error(e);
  return c.text("Server error", 500);
});

app.post("/rooms", async (c) => {
  const text = await c.req.text();
  const spec = JSON.parse(rule(() => validateRoomJson(text)));
  const masterKey = secret();
  const [room] = await insertWithFreshCodes("rooms", (code) => [
    { code: code(), name: spec.name, line_bonus: spec.lineBonus, missions: spec.missions, master_key: masterKey, demo: spec.demo },
  ]);
  const booths = await insertWithFreshCodes("booths", (code) =>
    spec.missions
      .filter((m: any) => m.kind.type === "booth")
      .map((m: any) => ({ code: code(), room_code: room.code, booth_id: m.kind.boothId, booth_name: m.kind.boothName, secret: secret() }))
  );
  return c.json({
    code: room.code,
    masterKey,
    booths: booths.map((b) => ({ boothId: b.booth_id, boothName: b.booth_name, code: b.code })),
  }, 201);
});

app.get("/rooms/:code", async (c) => c.json(bundleOf(await room(c.req.param("code"), "missions"))));

app.get("/booths/:code", async (c) => {
  const booth = must(
    await db.from("booths").select("room_code, booth_id, booth_name, secret").eq("code", c.req.param("code").toUpperCase()).maybeSingle(),
  ) ?? notFound(`No booth ${c.req.param("code")}`);
  return c.json({ roomCode: booth.room_code, boothId: booth.booth_id, boothName: booth.booth_name, secret: booth.secret });
});

app.post("/rooms/:code/players", async (c) => {
  const r = await room(c.req.param("code"));
  const { id, name, avatar = "⭐", secret = null } = await body(c);
  if (!isText(id) || !isText(name)) throw new HttpError(400, "A player needs an id and a name");
  if (typeof avatar !== "string" || avatar.length === 0 || avatar.length > 16) throw new HttpError(400, "An avatar is one emoji");
  if (secret !== null && !(isText(secret) && secret.length >= 16)) throw new HttpError(400, "A player secret is 16 to 100 characters");
  // ignoreDuplicates: joining again never replaces the secret, so knowing a player's id is not enough to sign as them.
  must(await db.from("players").upsert({ room_code: r.code, player_id: id, name, avatar, secret }, { ignoreDuplicates: true }));
  return c.body(null, 204);
});

app.post("/rooms/:code/players/:id/ready", async (c) => {
  const r = await room(c.req.param("code"));
  const ready = must(
    await db.from("players").update({ ready: true }).eq("room_code", r.code).eq("player_id", c.req.param("id")).select("player_id"),
  )!;
  if (ready.length === 0) throw new HttpError(400, "Join the room first");
  return c.body(null, 204);
});

app.post("/rooms/:code/results", async (c) => {
  const r = await room(c.req.param("code"));
  const batch = await body(c);
  if (!isText(batch.playerId) || !Array.isArray(batch.completions)) throw new HttpError(400, "Expected a result batch");
  const [player, done, booths] = await Promise.all([
    db.from("players").select("player_id").eq("room_code", r.code).eq("player_id", batch.playerId).maybeSingle(),
    db.from("completions").select("mission_id").eq("room_code", r.code).eq("player_id", batch.playerId),
    db.from("booths").select("booth_id, secret").eq("room_code", r.code),
  ]);
  if (!must(player)) throw new HttpError(400, "Join the room first");
  const accepted = new Set(must(done)!.map((d) => d.mission_id));
  const boothSecrets = Object.fromEntries(must(booths)!.map((b) => [b.booth_id, b.secret]));
  // ponytail: every secret in the room, up to 1000 players (PostgREST's row cap), and only for a batch with a meet mission.
  const meets = batch.completions.some((c: any) => c?.proof?.type === "meet");
  const playerSecrets = !meets ? {} : Object.fromEntries(
    must(await db.from("players").select("player_id, secret").eq("room_code", r.code).not("secret", "is", null))!
      .map((p) => [p.player_id, p.secret]),
  );

  const verdicts = [];
  for (const completion of batch.completions) {
    verdicts.push({ missionId: completion?.missionId, rejection: await accept(completion) });
  }
  return c.json(verdicts);

  async function accept(completion: any): Promise<string | null> {
    if (accepted.has(completion?.missionId)) return null; // the phone re-sent after a lost response
    const request = { room: bundleOf(r), completion, closedAt: r.closed_at, now: now(), boothSecrets, playerId: batch.playerId, playerSecrets };
    const { rejection, tokenId } = JSON.parse(rule(() => judgeJson(JSON.stringify(request))));
    if (rejection) return rejection;
    const { error } = await db.from("completions").insert({
      room_code: r.code,
      player_id: batch.playerId,
      mission_id: completion.missionId,
      accepted_at: now(),
      token_id: tokenId,
    });
    if (error?.code === "23505") return error.message.includes("token_id") ? "QR_ALREADY_USED" : null;
    if (error) throw error;
    accepted.add(completion.missionId);
    return null;
  }
});

app.get("/rooms/:code/leaderboard", async (c) => {
  const r = await room(c.req.param("code"));
  // ponytail: one query for up to 1000 players (PostgREST's row cap); page it if rooms get bigger.
  const players = must(
    await db.from("players").select("player_id, name, avatar, ready, completions(mission_id, accepted_at)").eq("room_code", r.code),
  )!;
  const progress = players.map((p) => ({
    id: p.player_id,
    name: p.name,
    avatar: p.avatar,
    ready: p.ready,
    accepted: Object.fromEntries(p.completions.map((d) => [d.mission_id, d.accepted_at])),
  }));
  return c.body(leaderboardJson(JSON.stringify({ room: bundleOf(r), players: progress })), 200, {
    "content-type": "application/json",
  });
});

app.post("/rooms/:code/start", async (c) => {
  const r = await masterRoom(c.req.param("code"), c.req.header("X-Master-Key"));
  must(await db.from("rooms").update({ started_at: now() }).eq("code", r.code).is("started_at", null));
  return c.body(null, 204);
});

app.post("/rooms/:code/close", async (c) => {
  const r = await masterRoom(c.req.param("code"), c.req.header("X-Master-Key"));
  must(await db.from("rooms").update({ closed_at: now() }).eq("code", r.code).is("closed_at", null));
  return c.body(null, 204);
});

Deno.serve(app.fetch);

/**
 * The room, its missions read from [missions]. Only GET /rooms/:code needs the preview photos and
 * logos; every other route judges or ranks, so it reads rule_missions, which leaves them out.
 */
async function room(code: string, missions: "missions" | "rule_missions" = "rule_missions"): Promise<RoomRow> {
  const columns = `code, name, line_bonus, master_key, closed_at, started_at, demo, missions:${missions}`;
  return must(await db.from("rooms").select(columns).eq("code", code.toUpperCase()).maybeSingle<RoomRow>()) ?? notFound(`No room ${code}`);
}

/** The room, if the request carries its master key. */
async function masterRoom(code: string, masterKey: string | undefined): Promise<RoomRow> {
  const r = await room(code);
  if (!sameSecret(masterKey ?? "", r.master_key)) throw new HttpError(403);
  return r;
}

const bundleOf = (r: RoomRow) => ({
  code: r.code,
  name: r.name,
  lineBonus: r.line_bonus,
  missions: r.missions,
  closed: r.closed_at !== null,
  demo: r.demo,
  started: r.started_at !== null,
});

/** Runs a Kotlin rule; what it rejects (bad input, unplayable room) is the caller's mistake. */
function rule(run: () => string): string {
  try {
    return run();
  } catch (e) {
    throw new HttpError(400, (e as Error).message);
  }
}

async function body(c: { req: { json(): Promise<any> } }): Promise<any> {
  try {
    return (await c.req.json()) ?? {};
  } catch {
    throw new HttpError(400, "Expected JSON");
  }
}

/** Inserts rows that each draw fresh random codes, drawing again if one is taken. */
async function insertWithFreshCodes(table: string, rows: (code: () => string) => any[]): Promise<any[]> {
  for (let attempt = 0; attempt < 5; attempt++) {
    const batch = rows(newCode);
    if (batch.length === 0) return batch;
    const { error } = await db.from(table).insert(batch);
    if (!error) return batch;
    if (error.code !== "23505") throw error;
  }
  throw new Error(`No free code in ${table}`);
}

function newCode(): string {
  return Array.from(crypto.getRandomValues(new Uint8Array(6)), (b) => CODE_ALPHABET[b % CODE_ALPHABET.length]).join("");
}

function secret(): string {
  return btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(32))))
    .replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "");
}

function sameSecret(given: string, expected: string): boolean {
  const a = new TextEncoder().encode(given), b = new TextEncoder().encode(expected);
  let diff = a.length ^ b.length;
  for (let i = 0; i < b.length; i++) diff |= (a[i] ?? 0) ^ b[i];
  return diff === 0;
}

const isText = (v: unknown) => typeof v === "string" && v.length > 0 && v.length <= 100;

function must<T>(result: { data: T; error: unknown }): T {
  if (result.error) throw result.error;
  return result.data;
}

function notFound(message: string): never {
  throw new HttpError(404, message);
}
