import { readFileSync, writeFileSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
const dist = new URL('../dist/', import.meta.url);
const manifest = JSON.parse(readFileSync(new URL('.vite/manifest.json', dist), 'utf8'));
const entryKeys = Object.keys(manifest).filter(k => manifest[k].isEntry);
if (entryKeys.length !== 1) throw new Error('Expected one frontend entry');
function graph(roots) {
    const visited = new Set(), files = new Set();
    function visit(key) {
        if (visited.has(key)) return;
        const chunk = manifest[key];
        if (!chunk) throw new Error(`Manifest chunk missing: ${key}`);
        visited.add(key);
        if (/\.(?:js|css)$/.test(chunk.file)) files.add(chunk.file);
        for (const css of chunk.css ?? []) files.add(css);
        for (const imported of chunk.imports ?? []) visit(imported);
    }
    roots.forEach(visit);
    return { visited, files };
}
const cache = new Map();
function measure(roots) {
    const { files } = graph(roots);
    const assets = [...files].map(file => {
        if (!cache.has(file)) {
            const content = readFileSync(new URL(file, dist));
            cache.set(file, { file, bytes: content.length, gzipBytes: gzipSync(content, { level: 4 }).length });
        }
        return cache.get(file);
    });
    return { bytes: assets.reduce((n, item) => n + item.bytes, 0), gzipBytes: assets.reduce((n, item) => n + item.gzipBytes, 0), assets };
}
const entry = entryKeys[0];
const initial = measure([entry]);
const initialGraph = graph([entry]).visited;
const dynamic = Object.keys(manifest).filter(k => manifest[k].isDynamicEntry);
const expected = ['pages/Home.tsx', 'pages/Friends.tsx', 'pages/RequestsPage.tsx', 'pages/Referrals.tsx', 'pages/ProfilePage.tsx', 'auth.tsx', 'about.tsx'];
const routeKeys = expected.map(name => dynamic.find(key => key.endsWith(`/${name}`) && !initialGraph.has(key)));
const missingRoutes = expected.filter((_name, index) => !routeKeys[index]);
const routes = Object.fromEntries(expected.flatMap((name, i) => routeKeys[i] ? [[name, measure([entry, routeKeys[i]])]] : []));
// Conservative, provisional limit for cold-load JS/CSS including the selected page.
const budget = { gzipBytes: 500 * 1024, bytes: 1800 * 1024 };
const exceeded = Object.entries({ initial, ...routes }).filter(([, m]) => m.gzipBytes > budget.gzipBytes || m.bytes > budget.bytes).map(([name]) => name);
const report = { initial, routes, budget, dynamicEntries: dynamic, missingRoutes, exceeded };
writeFileSync(new URL('.vite/bundle-report.json', dist), JSON.stringify(report, null, 2) + '\n');
console.log(JSON.stringify(report, null, 2));
if (missingRoutes.length || exceeded.length) process.exitCode = 1;
