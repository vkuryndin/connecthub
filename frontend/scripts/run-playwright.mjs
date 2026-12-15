import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
const [mode, ...extra] = process.argv.slice(2);
const modes = {
    matrix: { env: 'E2E_MATRIX', args: ['--project=firefox', '--project=webkit', '--project=android', '--project=iphone'] },
    performance: { env: 'E2E_PERF', args: ['performance.spec.ts', '--project=chromium'] },
    visual: { env: 'E2E_VISUAL', args: ['visual.spec.ts', '--project=chromium'] },
};
const config = modes[mode];
if (!config) throw new Error(`Unknown Playwright mode: ${mode}`);
const cli = fileURLToPath(new URL('../node_modules/@playwright/test/cli.js', import.meta.url));
const result = spawnSync(process.execPath, [cli, 'test', ...config.args, ...extra], { stdio: 'inherit', env: { ...process.env, [config.env]: '1' } });
if (result.error) throw result.error;
process.exit(result.status ?? 1);
