import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { createServer } from 'node:net';
import { once } from 'node:events';

const reservation = createServer();
reservation.listen(0, '127.0.0.1');
await once(reservation, 'listening');
const { port } = reservation.address();
await new Promise((resolve, reject) => reservation.close(error => error ? reject(error) : resolve()));
const endpoint = `ws://127.0.0.1:${port}/room`;
const server = spawn('server/build/install/server/bin/server', [], {
  env: { ...process.env, LOOP_HOST: '127.0.0.1', LOOP_PORT: String(port) },
  stdio: ['ignore', 'ignore', 'pipe'],
});
const sockets = new Set();
const letTimePass = ms => new Promise(resolve => setTimeout(resolve, ms));
let logs = '';
server.stderr.on('data', data => { logs = (logs + data).slice(-4096); });

async function connect() {
  const socket = new WebSocket(endpoint);
  sockets.add(socket);
  await new Promise((resolve, reject) => {
    socket.addEventListener('open', resolve, { once: true });
    socket.addEventListener('error', reject, { once: true });
  });
  const queue = [];
  socket.addEventListener('message', event => queue.push(JSON.parse(event.data)));
  return {
    send: message => socket.send(JSON.stringify(message)),
    close: () => socket.close(1000),
    async receive(predicate, label) {
      const start = performance.now();
      while (performance.now() - start < 4000) {
        const value = queue.shift();
        if (value && predicate(value)) return value;
        if (!value) await letTimePass(10);
      }
      throw new Error(`Timed out waiting for ${label}`);
    },
  };
}

async function command(actor, peer, room, action, value = 0) {
  actor.send({ action, version: room.version, value });
  const updated = x => x.room?.version === room.version + 1;
  const [a, b] = await Promise.all([actor.receive(updated, action), peer.receive(updated, action)]);
  assert.deepEqual(a.room, b.room);
  return a.room;
}

try {
  let host;
  for (let i = 0; i < 80 && !host; i++) {
    if (server.exitCode != null) throw new Error(`Server exited: ${server.exitCode}\n${logs}`);
    try { host = await connect(); } catch { await letTimePass(100); }
  }
  assert.ok(host, `Server did not start\n${logs}`);
  host.send({action:'create', name:'Mina', rotating:true, value:101});
  const h = await host.receive(x => x.selfId, 'room created');
  assert.match(h.room.code, /^\d{6}$/);
  assert.equal(h.echo, 101);
  const guest = await connect();
  guest.send({action:'join', name:'Lin', code:h.room.code});
  const g = await guest.receive(x => x.selfId, 'guest joined');
  assert.equal(g.room.members.length, 2);
  assert.equal(g.room.controllerId, h.selfId);
  await host.receive(x => x.room?.members.length === 2, 'both present');
  guest.send({action:'seek', version:g.room.version, value:30000});
  assert.match((await guest.receive(x => x.error, 'guest denied')).error, /控制权/);
  const playing = await command(host, guest, g.room, 'play');
  assert.equal(playing.playing, true);
  await letTimePass(140);
  const paused = await command(host, guest, playing, 'pause');
  assert.equal(paused.playing, false);
  assert.ok(paused.anchorMs >= 100, `Unexpected position ${paused.anchorMs}`);
  const jumped = await command(host, guest, paused, 'seek', 20000);
  assert.equal(jumped.anchorMs, 20000);
  host.send({action:'play', version:paused.version});
  assert.match((await host.receive(x => x.error, 'stale command denied')).error, /重试/);
  const passed = await command(host, guest, jumped, 'pass');
  assert.equal(passed.controllerId, g.selfId);
  const clip = await command(guest, host, passed, 'clip', 1);
  assert.equal(clip.startMs, 60000);
  assert.equal(clip.anchorMs, 60000);
  assert.equal(clip.playing, false);
  const replacement = await connect();
  replacement.send({action:'join', name:'Lin', code:h.room.code, token:g.token});
  const resumed = await replacement.receive(x => x.selfId, 'existing session replaced');
  assert.equal(resumed.selfId, g.selfId);
  assert.deepEqual(resumed.room, clip);
  replacement.close();
  await letTimePass(200);
  const again = await connect();
  again.send({action:'join', name:'Lin', code:h.room.code, token:g.token});
  const restored = await again.receive(x => x.selfId, 'identity restored after disconnect');
  assert.equal(restored.selfId, g.selfId);
  assert.deepEqual(restored.room, clip);
  again.send({action:'leave'});
  const departed = await host.receive(x => x.room?.members.length === 1, 'controller disconnected');
  assert.equal(departed.room.controllerId, h.selfId);
  const returned = await connect();
  returned.send({action:'join', name:'Lin', code:h.room.code});
  const returnedReply = await returned.receive(x => x.selfId, 'join after disconnect');
  assert.equal(returnedReply.room.anchorMs, departed.room.anchorMs);
  assert.equal(returnedReply.room.controllerId, h.selfId);
  for (const name of ['Alice', 'Bob', 'Chris']) {
    const extra = await connect();
    extra.send({action:'join', name, code:h.room.code});
    await extra.receive(x => x.selfId, `${name} joined`);
  }
  const full = await connect();
  full.send({action:'join', name:'Dana', code:h.room.code});
  assert.match((await full.receive(x => x.error, 'sixth participant denied')).error, /5 人/);
  console.log('PASS: two live WebSocket clients, playback commands, version checks, handoff, reconnect and five-person capacity');
} finally {
  for (const socket of sockets) if (socket.readyState === WebSocket.OPEN) socket.close();
  server.kill();
}
