// End-to-end check of the deployed bingoal Edge Function. Creates one throwaway room.
// node supabase/smoke.mjs https://yqeewryluvjarjqfvmkx.supabase.co/functions/v1/bingoal
import assert from "node:assert/strict";
import { createHmac, randomBytes } from "node:crypto";

const base = process.argv[2] ?? assert.fail("usage: node supabase/smoke.mjs <function URL>");
const now = () => Math.floor(Date.now() / 1000);

async function call(method, path, body, headers = {}) {
  const res = await fetch(base + path, {
    method,
    headers: { "content-type": "application/json", ...headers },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  return { status: res.status, json: res.headers.get("content-type")?.includes("json") ? JSON.parse(text) : text };
}

/** A booth QR (BG1) or a player's own QR (BP1), signed the way BoothToken does it. */
function qr(roomCode, signerId, secret, prefix = "BG1") {
  const payload = `${prefix}.${roomCode}.${signerId}.${randomBytes(12).toString("hex")}.${now()}`;
  return `${payload}.${createHmac("sha256", secret).update(payload).digest("base64url")}`;
}

const photo = (i) => ({ id: `m${i}`, title: `Target ${i}`, kind: { type: "photo", reference: [1, 0, 0], preview: "" } });
const booth = { id: "visit-kopi", title: "Visit Kopi", kind: { type: "booth", boothId: "kopi", boothName: "Kopi Nusantara", logo: "TE9HTw" } };
const meet = { id: "meet", title: "Meet someone", kind: { type: "meet", count: 1 } };
const missions = [1, 2, 3, 4, 5, 6].map(photo).concat(booth, meet);
const playerSecret = (id) => `secret-of-${id}-0123456789`;
const match = { type: "photo", descriptor: [1, 0, 0] };
const done = (missionId, proof, at = now()) => ({ missionId, completedAt: at, proof });
const submit = async (code, playerId, ...completions) => {
  const r = await call("POST", `/rooms/${code}/results`, { playerId, completions });
  assert.equal(r.status, 200, JSON.stringify(r.json));
  return r.json.map((v) => v.rejection);
};

let r = await call("POST", "/rooms", { name: "Smoke test", missions: missions.slice(1) });
assert.equal(r.status, 400, "a room whose missions fit no board is refused");

r = await call("POST", "/rooms", { name: "Smoke test", missions });
assert.equal(r.status, 201, JSON.stringify(r.json));
const { code, masterKey, booths } = r.json;
assert.equal(code.length, 6);

assert.equal((await call("GET", "/rooms/NOPE42")).status, 404);
r = await call("GET", `/rooms/${code.toLowerCase()}`);
assert.deepEqual(r.json.missions.map((m) => m.id), missions.map((m) => m.id));
assert.equal(r.json.missions.find((m) => m.id === "visit-kopi").kind.logo, "TE9HTw", "joining phones get the photos and logos");
assert.equal(r.json.lineBonus, 50);
assert.equal(r.json.closed, false);
assert.equal(r.json.demo, false);
assert.equal(r.json.started, false, "a new room waits in the lobby");

r = await call("GET", `/booths/${booths[0].code}`);
assert.deepEqual([r.json.roomCode, r.json.boothId], [code, "kopi"]);
const secret = r.json.secret;

assert.equal((await call("POST", `/rooms/${code}/results`, { playerId: "ghost", completions: [] })).status, 400);
// Joining again as "a" with another secret must not take over a's QR.
for (const [id, secret] of [["a", playerSecret("a")], ["b", playerSecret("b")], ["a", "an-impostor-secret-123"]]) {
  assert.equal((await call("POST", `/rooms/${code}/players`, { id, name: `Player ${id}`, avatar: id === "a" ? "🦊" : undefined, secret })).status, 204);
}

// The lobby: nothing counts until the Room Master starts the game.
assert.deepEqual(await submit(code, "a", done("m1", match)), ["NOT_STARTED"]);
assert.equal((await call("POST", `/rooms/${code}/players/ghost/ready`)).status, 400);
assert.equal((await call("POST", `/rooms/${code}/players/a/ready`)).status, 204);
r = await call("GET", `/rooms/${code}/leaderboard`);
assert.equal(r.json.started, false);
assert.deepEqual(
  r.json.standings.map((s) => [s.playerId, s.avatar, s.ready ?? false]).sort(),
  [["a", "🦊", true], ["b", "⭐", false]],
);
assert.equal((await call("POST", `/rooms/${code}/start`, undefined, { "X-Master-Key": "guess" })).status, 403);
assert.equal((await call("POST", `/rooms/${code}/start`, undefined, { "X-Master-Key": masterKey })).status, 204);
assert.equal((await call("GET", `/rooms/${code}`)).json.started, true);

const ticket = { type: "booth", token: qr(code, "kopi", secret) };
assert.deepEqual(
  await submit(code, "a", done("m1", match), done("m2", { type: "photo", descriptor: [0, 1, 0] }), done("nope", match), done("visit-kopi", ticket)),
  [null, "PHOTO_MISMATCH", "UNKNOWN_MISSION", null],
);
assert.deepEqual(await submit(code, "b", done("visit-kopi", ticket), done("m1", match)), ["QR_ALREADY_USED", null]);
assert.deepEqual(await submit(code, "b", done("visit-kopi", { type: "booth", token: qr(code, "kopi", "guess") })), ["QR_FORGED"]);
assert.deepEqual(await submit(code, "a", done("m1", match), done("visit-kopi", ticket)), [null, null], "re-sending is harmless");

const met = (id, secret = playerSecret(id)) => ({ type: "meet", qrs: [qr(code, id, secret, "BP1")] });
assert.deepEqual(await submit(code, "b", done("meet", met("a", "an-impostor-secret-123")), done("meet", met("b"))), ["QR_FORGED", "MEET_YOURSELF"]);
assert.deepEqual(await submit(code, "b", done("meet", { type: "meet", qrs: [qr(code, "a", playerSecret("a"))] })), ["QR_NOT_PLAYER"]);
assert.deepEqual(await submit(code, "a", done("meet", met("b"))), [null]);

r = await call("GET", `/rooms/${code}/leaderboard`);
assert.deepEqual(r.json.standings.map((s) => [s.playerId, s.completed]), [["a", 3], ["b", 1]]);
assert.equal(r.json.standings[1].score, 10);
assert.deepEqual([r.json.missionCounts.m1, r.json.missionCounts["visit-kopi"], r.json.missionCounts.meet], [2, 1, 1]);

assert.equal((await call("POST", `/rooms/${code}/close`, undefined, { "X-Master-Key": "guess" })).status, 403);
assert.equal((await call("POST", `/rooms/${code}/close`, undefined, { "X-Master-Key": masterKey })).status, 204);
assert.equal((await call("GET", `/rooms/${code}`)).json.closed, true);
assert.deepEqual(await submit(code, "b", done("m3", match, now() - 600), done("m4", match, now() + 60)), [null, "ROOM_CLOSED"]);

console.log(`✓ bingoal Edge Function works (room ${code})`);
