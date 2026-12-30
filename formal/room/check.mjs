#!/usr/bin/env node
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import fs from 'node:fs';

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, '..');
const jar = path.join(root, 'tla2tools.jar');
const javaHome = process.env.JAVA_HOME;
const java = javaHome ? path.join(javaHome, 'bin', 'java') : 'java';

if (!fs.existsSync(jar)) {
  console.error(`Missing ${jar}. Download tla2tools.jar into formal/.`);
  process.exit(2);
}

function run(spec, expectFail = false) {
  const args = ['-cp', jar, 'tlc2.TLC', '-config', `${spec}.cfg`, '-workers', 'auto', '-cleanup', spec];
  const result = spawnSync(java, args, { cwd: here, encoding: 'utf8' });
  const out = `${result.stdout || ''}${result.stderr || ''}`;
  fs.writeFileSync(path.join(here, `${spec}.tlc.out`), out);
  if (result.error) {
    console.error(`${spec}: could not run TLC: ${result.error.message}`);
    process.exit(1);
  }
  const failed = /Error:|Invariant .* is violated|TLC threw/i.test(out) || result.status !== 0;
  const modelOk = /Model checking completed. No error has been found/i.test(out);
  if (expectFail) {
    if (!failed || !/Invariant Inv is violated\./i.test(out)) {
      console.error(`${spec}: TLC did not report the expected Inv violation\n${out.slice(-4000)}`);
      process.exit(1);
    }
    console.log(`${spec}: FAIL as expected (checker caught the planted bug)`);
    return;
  }
  if (!modelOk || failed) {
    console.error(`${spec}: TLC did not pass\n${out.slice(-4000)}`);
    process.exit(result.status || 1);
  }
  console.log(`${spec}: PASS`);
}

const mode = process.argv[2] || 'all';
if (mode === 'broken') run('RoomBroken', true);
else if (mode === 'room') run('Room', false);
else {
  run('Room', false);
  run('RoomBroken', true);
}
