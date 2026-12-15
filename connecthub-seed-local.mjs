// ConnectHub demo data, local backend only. Node.js 20+; no npm packages required.
// Run only when the local backend's DB_URL points to your local development DB.
import { randomBytes } from 'node:crypto';

const BASE = 'http://127.0.0.1:8080';
const N = 1000;
const WORKERS = 4;
const prefix = `demo_${Date.now().toString(36)}_${randomBytes(3).toString('hex')}`;
const users = new Array(N);
const totals = { accepted: 0, pending: 0, rejected: 0, cancelled: 0 };
let registered = 0;
const pad = (n) => String(n).padStart(4, '0');

async function api(path, { actor, method = 'GET', body } = {}) {
  if (!path.startsWith('/')) throw new Error('Invalid API path');
  const headers = { Accept: 'application/json' };
  if (actor) headers['X-User-Id'] = actor;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const res = await fetch(BASE + path, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body),
    redirect: 'error', signal: AbortSignal.timeout(20000),
  });
  const text = await res.text();
  if (!res.ok) throw new Error(`${method} ${path}: HTTP ${res.status} ${text.slice(0, 400)}`);
  return text ? JSON.parse(text) : null;
}

// Limit concurrency, stop issuing work after an error and let in-flight calls finish.
async function work(items, fn, label) {
  let next = 0, done = 0, error;
  await Promise.all(Array.from({ length: Math.min(WORKERS, items.length) }, async () => {
    while (!error && next < items.length) {
      const item = items[next++];
      try {
        await fn(item);
        done++;
        if (done % 100 === 0 || done === items.length) console.log(`${label}: ${done}/${items.length}`);
      } catch (e) { error ??= e; }
    }
  }));
  if (error) throw error;
}

async function register(i, inviter) {
  const login = i === 0 ? `${prefix}_inviter` : i === 1 ? `${prefix}_main` : `${prefix}_user_${pad(i)}`;
  const result = await api('/api/users', {
    method: 'POST', body: { login, ...(inviter ? { referralCode: inviter.referralCode } : {}) },
  });
  if (typeof result?.id !== 'string' || !/^[A-Z0-9]{8}$/.test(result.referralCode)) throw new Error(`Unexpected registration response: ${login}`);
  users[i] = { ...result, login };
  registered++;
}

async function connect({ from, to, status }) {
  const sender = users[from].id, recipient = users[to].id;
  const request = await api('/api/friend-requests', { method: 'POST', actor: sender, body: { recipientId: recipient } });
  if (typeof request?.id !== 'string') throw new Error('Missing friend request ID');
  if (status !== 'pending') {
    const decision = { accepted: 'accept', rejected: 'reject', cancelled: 'cancel' }[status];
    await api(`/api/friend-requests/${encodeURIComponent(request.id)}/${decision}`, {
      method: 'POST', actor: status === 'cancelled' ? sender : recipient,
    });
  }
  totals[status]++;
}

function range(start, end) { return Array.from({ length: end - start }, (_, i) => start + i); }

async function main() {
  if (process.argv.length !== 3 || process.argv[2] !== '--confirm-local-db') {
    throw new Error('Confirm that IDEA DB_URL points to your local development database, then run with --confirm-local-db.');
  }
  const info = await api('/actuator/info');
  if (info?.build?.name !== 'connecthub' || info?.runtime?.environment !== 'local') {
    throw new Error('Refusing to seed: expected ConnectHub in environment local at 127.0.0.1:8080.');
  }
  if ((await api('/actuator/health'))?.status !== 'UP') throw new Error('Local database is not healthy.');
  console.log(`Local ConnectHub verified; seed prefix: ${prefix}`);
  await register(0);
  await register(1, users[0]);
  console.log(`MAIN LOGIN: ${users[1].login}\nMAIN ID: ${users[1].id}\nMAIN REFERRAL CODE: ${users[1].referralCode}`);
  await work(range(2, 102), i => register(i, users[1]), 'Main referrals');
  await work(range(102, N), i => register(i, i % 3 !== 0 ? users[2 + i % 100] : undefined), 'Other users');

  // Main account: distinct counterparts; every accepted request creates a friendship.
  const mainJobs = [
    ...range(2, 122).map(to => ({ from: 1, to, status: 'accepted' })),
    ...range(122, 157).map(from => ({ from, to: 1, status: 'pending' })),
    ...range(157, 197).map(to => ({ from: 1, to, status: 'pending' })),
    ...range(197, 217).map(to => ({ from: 1, to, status: 'rejected' })),
    ...range(217, 237).map(to => ({ from: 1, to, status: 'cancelled' })),
  ];
  // Sequential for the high-degree account to avoid contention on the same user row.
  for (const [i, job] of mainJobs.entries()) {
    await connect(job);
    if ((i + 1) % 50 === 0 || i + 1 === mainJobs.length) console.log(`Main requests: ${i + 1}/${mainJobs.length}`);
  }

  // Ring graph over all other accounts: four distinct undirected neighbours forward.
  // This produces 3996 unique pairs; no duplicates, self-links or overlap with main.
  const others = [0, ...range(2, N)];
  const background = [];
  for (let i = 0; i < others.length; i++) {
    for (let d = 1; d <= 4; d++) {
      let from = others[i], to = others[(i + d) % others.length];
      if ((i + d) % 2 === 0) [from, to] = [to, from];
      const k = (i * 4 + d - 1) % 20;
      const status = k < 14 ? 'accepted' : k < 17 ? 'pending' : k < 19 ? 'rejected' : 'cancelled';
      background.push({ from, to, status });
    }
  }
  await work(background, connect, 'Other requests');

  const id = users[1].id;
  const expected = [
    ['/api/me/friends?page=0&size=10', 120],
    ['/api/me/friend-requests/incoming?page=0&size=10', 35],
    ['/api/me/friend-requests/outgoing?page=0&size=10&status=pending', 40],
    ['/api/me/friend-requests/outgoing?page=0&size=10', 200],
    ['/api/me/referrals?page=0&size=10', 100],
  ];
  for (const [path, count] of expected) {
    const page = await api(path, { actor: id });
    if (page?.total !== count || page?.items?.length !== 10) throw new Error(`Verification failed: ${path}; expected total ${count}, got ${page?.total}`);
  }
  console.log('\nDONE. Verified main account pagination and counts.');
  console.log(`New users: ${registered}; friendships: ${totals.accepted}; requests: ${JSON.stringify(totals)}`);
  console.log(`Open http://localhost:5173 and sign in with ID: ${id}`);
  console.log(`Main login: ${users[1].login}; referral code: ${users[1].referralCode}`);
}

main().catch(error => {
  console.error('\nSTOPPED:', error.message);
  console.error(`Partial data may remain. Run prefix: ${prefix}; confirmed users: ${registered}; completed requests: ${JSON.stringify(totals)}`);
  if (users[1]) console.error(`Main ID: ${users[1].id}`);
  console.error('No records were deleted. A new execution creates a separate demo dataset.');
  process.exitCode = 1;
});
