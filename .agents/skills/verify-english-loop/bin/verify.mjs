#!/usr/bin/env node
/**
 * Verification harness for 同频英语 / EnglishLoop.
 * Commands: launch | doctor | drive-room | drive-solo-demo | cleanup | evidence-dir
 */
import assert from 'node:assert/strict';
import { spawn, spawnSync } from 'node:child_process';
import { createServer } from 'node:net';
import { once } from 'node:events';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(__dirname, '../../../..');
const statePath = path.join(repo, 'artifacts', 'verify-english-loop', 'run-state.json');
const evidenceRoot = path.join(repo, 'artifacts', 'verify-english-loop');

const windows = process.platform === 'win32';
const javaHome = process.env.JAVA_HOME;
const sdkHome = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT;
const adb = process.env.ADB || (sdkHome ? path.join(sdkHome, 'platform-tools', windows ? 'adb.exe' : 'adb') : 'adb');
const apk = path.join(repo, 'app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk');
const serverBin = path.join(repo, 'server', 'build', 'install', 'server', 'bin', process.platform === 'win32' ? 'server.bat' : 'server');
const pkg = 'study.loop.english';
const activity = 'study.loop.english/study.loop.MainActivity';

function loadState() {
  if (!fs.existsSync(statePath)) return {};
  return JSON.parse(fs.readFileSync(statePath, 'utf8'));
}

function saveState(state) {
  fs.mkdirSync(path.dirname(statePath), { recursive: true });
  fs.writeFileSync(statePath, JSON.stringify(state, null, 2));
}

function evidenceDir(feature) {
  const dir = path.join(evidenceRoot, feature || 'misc');
  fs.mkdirSync(dir, { recursive: true });
  return dir;
}

function run(cmd, args, opts = {}) {
  const result = spawnSync(cmd, args, {
    cwd: repo,
    encoding: 'utf8',
    env: { ...process.env, JAVA_HOME: javaHome },
    ...opts,
  });
  return result;
}

function gradle(...tasks) {
  const gradlew = windows ? '.\\gradlew.bat' : './gradlew';
  const args = [...tasks, '--console=plain'];
  const result = windows
    ? run([gradlew, ...args].join(' '), [], { shell: true, timeout: 600000 })
    : run(gradlew, args, { timeout: 600000 });
  if (result.status !== 0) {
    throw new Error(`gradle ${tasks.join(' ')} failed\n${result.error?.message || ''}\n${result.stdout || ''}\n${result.stderr || ''}`);
  }
  return result;
}

async function freePort() {
  const reservation = createServer();
  reservation.listen(0, '127.0.0.1');
  await once(reservation, 'listening');
  const { port } = reservation.address();
  await new Promise((resolve, reject) => reservation.close(error => (error ? reject(error) : resolve())));
  return port;
}

async function launch() {
  assert.ok(!fs.existsSync(statePath), 'Run cleanup before launching another verification instance');
  const runId = `run-${Date.now()}`;
  const out = evidenceDir('_launch');
  console.log('Building app + server…');
  gradle(':app:assembleDebug', ':server:installDist');
  assert.ok(fs.existsSync(apk), `APK missing: ${apk}`);
  assert.ok(fs.existsSync(serverBin), `Server missing: ${serverBin}`);

  const port = await freePort();
  const logPath = path.join(out, 'server.log');
  const logFile = fs.openSync(logPath, 'w');
  let server;
  try {
    server = spawn(windows ? `"${serverBin}"` : serverBin, [], {
      cwd: repo,
      env: { ...process.env, JAVA_HOME: javaHome, LOOP_HOST: '127.0.0.1', LOOP_PORT: String(port) },
      shell: windows,
      detached: true,
      windowsHide: true,
      stdio: ['ignore', logFile, logFile],
    });
    await once(server, 'spawn');
  } finally {
    fs.closeSync(logFile);
  }

  const endpoint = `ws://127.0.0.1:${port}/room`;
  let ready = false;
  for (let i = 0; i < 80 && !ready; i++) {
    if (server.exitCode != null) throw new Error(`Server exited early: ${server.exitCode}; see ${logPath}`);
    try {
      const socket = new WebSocket(endpoint);
      await new Promise((resolve, reject) => {
        socket.addEventListener('open', resolve, { once: true });
        socket.addEventListener('error', reject, { once: true });
      });
      socket.close();
      ready = true;
    } catch {
      await new Promise(r => setTimeout(r, 100));
    }
  }
  if (!ready) {
    stopServer(server.pid);
    throw new Error(`Server not ready; see ${logPath}`);
  }

  const devices = run(adb, ['devices']).stdout || '';
  fs.writeFileSync(path.join(out, 'adb-devices.txt'), devices);
  const serial = (devices.split('\n').map(l => l.trim()).find(l => l.endsWith('\tdevice')) || '').split('\t')[0] || null;

  let apkInstalled = false;
  if (serial) {
    const install = run(adb, ['-s', serial, 'install', '-r', apk]);
    fs.writeFileSync(path.join(out, 'adb-install.txt'), `${install.stdout}\n${install.stderr}`);
    apkInstalled = install.status === 0;
    if (apkInstalled) {
      run(adb, ['-s', serial, 'shell', 'am', 'start', '-n', activity]);
    }
  }

  const state = {
    runId,
    pid: server.pid,
    port,
    endpoint,
    serial,
    apkInstalled,
    apk,
    startedAt: new Date().toISOString(),
  };
  saveState(state);
  server.unref();
  fs.writeFileSync(path.join(out, 'launch.json'), JSON.stringify(state, null, 2));
  console.log(JSON.stringify({ ok: true, ...state, note: serial ? 'Android device attached' : 'No Android device; room WS path still usable' }, null, 2));
}

function doctor() {
  const state = loadState();
  const checks = [];
  const push = (name, pass, detail, required = true) => {
    checks.push({ name, pass, detail, required });
  };

  push('run-state', Boolean(state.pid && state.endpoint), state.endpoint || 'missing launch state — run launch first');
  if (state.pid) {
    try {
      process.kill(state.pid, 0);
      push('server-process', true, `pid ${state.pid}`);
    } catch {
      push('server-process', false, `pid ${state.pid} not running`);
    }
  }
  push('apk-on-disk', fs.existsSync(apk), apk);
  push('server-bin', fs.existsSync(serverBin), serverBin);

  const devices = run(adb, ['devices']).stdout || '';
  const serial = (devices.split('\n').map(l => l.trim()).find(l => l.endsWith('\tdevice')) || '').split('\t')[0] || null;
  push('android-device', Boolean(serial), serial || 'none attached (solo UI drive blocked)', false);
  if (serial) {
    const pkgOut = run(adb, ['-s', serial, 'shell', 'pm', 'path', pkg]);
    push('apk-installed', (pkgOut.stdout || '').includes(pkg), pkgOut.stdout || pkgOut.stderr, false);
  }

  const ok = checks.every(check => !check.required || check.pass);
  const report = { ok, androidReady: ok && Boolean(serial) && checks.every(check => check.pass), checks };
  const dir = evidenceDir('_doctor');
  fs.writeFileSync(path.join(dir, 'doctor.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report, null, 2));
  process.exit(ok ? 0 : 1);
}

async function connect(endpoint, sockets) {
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
        if (!value) await new Promise(r => setTimeout(r, 10));
      }
      throw new Error(`Timed out waiting for ${label}`);
    },
  };
}

async function driveRoom() {
  const state = loadState();
  assert.ok(state.endpoint, 'launch first');
  const dir = evidenceDir('create-join-room');
  const sockets = new Set();
  const log = [];
  try {
    const host = await connect(state.endpoint, sockets);
    host.send({ action: 'create', name: 'VerifyHost', rotating: true, value: 42 });
    const created = await host.receive(x => x.selfId, 'room created');
    assert.match(created.room.code, /^\d{6}$/);
    log.push({ step: 'create', room: created.room, selfId: created.selfId });

    const guest = await connect(state.endpoint, sockets);
    guest.send({ action: 'join', name: 'VerifyGuest', code: created.room.code });
    const joined = await guest.receive(x => x.selfId, 'guest joined');
    assert.equal(joined.room.members.length, 2);
    assert.equal(joined.room.controllerId, created.selfId);
    log.push({ step: 'join', room: joined.room, selfId: joined.selfId });

    host.send({ action: 'play', version: joined.room.version });
    const playing = await host.receive(x => x.room?.playing === true, 'playing');
    const guestPlaying = await guest.receive(x => x.room?.playing === true, 'guest playback update');
    assert.deepEqual(guestPlaying.room, playing.room);
    log.push({ step: 'play', room: playing.room, guestVersion: guestPlaying.room.version });

    guest.send({ action: 'seek', version: playing.room.version, value: 1000 });
    const denied = await guest.receive(x => x.error, 'guest denied');
    assert.match(denied.error, /控制权/);
    log.push({ step: 'guest-denied', error: denied.error });

    fs.writeFileSync(path.join(dir, 'trace.json'), JSON.stringify(log, null, 2));
    fs.writeFileSync(path.join(dir, 'PROOF.txt'), [
      'feature: create-join-room',
      `endpoint: ${state.endpoint}`,
      `room code: ${created.room.code}`,
      `members: ${joined.room.members.map(m => m.name).join(', ')}`,
      `controller: ${joined.room.controllerId}`,
      `guest seek denied: ${denied.error}`,
      `playing after host play: ${playing.room.playing}`,
      `guest playback snapshot matched host at version: ${guestPlaying.room.version}`,
    ].join('\n'));
    console.log(JSON.stringify({ ok: true, feature: 'create-join-room', evidence: dir, code: created.room.code }, null, 2));
  } finally {
    for (const socket of sockets) if (socket.readyState === WebSocket.OPEN) socket.close();
  }
}

function uiaDump(serial) {
  run(adb, ['-s', serial, 'shell', 'uiautomator', 'dump', '/sdcard/verify-ui.xml']);
  const pull = run(adb, ['-s', serial, 'shell', 'cat', '/sdcard/verify-ui.xml']);
  return pull.stdout || '';
}

function findCenter(xml, text) {
  const re = new RegExp(`text="${text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}"[^>]*bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]"`);
  const m = xml.match(re);
  if (!m) {
    const re2 = new RegExp(`bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]"[^>]*text="${text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}"`);
    const m2 = xml.match(re2);
    if (!m2) return null;
    return { x: (Number(m2[1]) + Number(m2[3])) / 2, y: (Number(m2[2]) + Number(m2[4])) / 2 };
  }
  return { x: (Number(m[1]) + Number(m[3])) / 2, y: (Number(m[2]) + Number(m[4])) / 2 };
}

function tap(serial, point) {
  run(adb, ['-s', serial, 'shell', 'input', 'tap', String(Math.round(point.x)), String(Math.round(point.y))]);
}

async function driveSoloDemo() {
  const state = loadState();
  const dir = evidenceDir('solo-demo-lesson');
  const devices = run(adb, ['devices']).stdout || '';
  const serial = state.serial || (devices.split('\n').map(l => l.trim()).find(l => l.endsWith('\tdevice')) || '').split('\t')[0];
  if (!serial) {
    const msg = 'No Android device/emulator. Attach one, re-run launch, then drive-solo-demo.';
    fs.writeFileSync(path.join(dir, 'SKIPPED.txt'), msg);
    console.error(msg);
    process.exit(2);
  }
  run(adb, ['-s', serial, 'shell', 'am', 'start', '-n', activity]);
  await new Promise(r => setTimeout(r, 1500));
  let xml = uiaDump(serial);
  fs.writeFileSync(path.join(dir, 'home.xml'), xml);
  const demo = findCenter(xml, '试学内置对话');
  assert.ok(demo, 'Could not find 试学内置对话 on screen');
  tap(serial, demo);
  await new Promise(r => setTimeout(r, 2500));
  xml = uiaDump(serial);
  fs.writeFileSync(path.join(dir, 'lesson.xml'), xml);
  assert.ok(xml.includes('下一句') || xml.includes('双语') || xml.includes('日常对话'), 'Lesson controls not visible');
  const shot = path.join(dir, 'lesson.png');
  const shotResult = spawnSync(adb, ['-s', serial, 'exec-out', 'screencap', '-p'], { encoding: 'buffer', maxBuffer: 20 * 1024 * 1024 });
  if (shotResult.status === 0 && shotResult.stdout) fs.writeFileSync(shot, shotResult.stdout);
  fs.writeFileSync(path.join(dir, 'PROOF.txt'), [
    'feature: solo-demo-lesson',
    `serial: ${serial}`,
    'action: tapped 试学内置对话',
    `lesson ui contains 下一句: ${xml.includes('下一句')}`,
    `lesson ui contains 双语: ${xml.includes('双语')}`,
    `screenshot: ${fs.existsSync(shot) ? shot : 'missing'}`,
  ].join('\n'));
  console.log(JSON.stringify({ ok: true, feature: 'solo-demo-lesson', evidence: dir }, null, 2));
}

function stopServer(pid) {
  if (windows) {
    spawnSync('taskkill', ['/PID', String(pid), '/T', '/F']);
  } else {
    try {
      process.kill(-pid, 'SIGTERM');
    } catch (error) {
      if (error.code !== 'ESRCH') throw error;
    }
  }
}

function cleanup() {
  const state = loadState();
  if (state.pid) stopServer(state.pid);
  if (fs.existsSync(statePath)) fs.unlinkSync(statePath);
  console.log(JSON.stringify({ ok: true, cleanedPid: state.pid || null, evidenceKept: evidenceRoot }, null, 2));
}

const cmd = process.argv[2];
const commands = {
  launch,
  doctor,
  'drive-room': driveRoom,
  'drive-solo-demo': driveSoloDemo,
  cleanup,
  'evidence-dir': () => console.log(evidenceRoot),
};

if (!commands[cmd]) {
  console.error(`Usage: node verify.mjs <${Object.keys(commands).join('|')}>`);
  process.exit(2);
}

await commands[cmd]();
