import { test, expect } from '@playwright/test';
import { createUser, openScreen, signIn, screens, waitForScreenData } from './quality-fixtures';

// V8 offsets are UTF-16 code units. Nested ranges override their enclosing
// range, including branches with count=0; summing ranges would double count.
type CoverageRange = { startOffset: number; endOffset: number; count: number };

function usedCodeUnits(ranges: CoverageRange[]): number {
    const sorted = ranges.filter(r => r.endOffset > r.startOffset)
        .sort((a, b) => a.startOffset - b.startOffset || b.endOffset - a.endOffset || b.count - a.count);
    const active: CoverageRange[] = [];
    let cursor = 0;
    let used = 0;
    const advance = (position: number) => {
        while (active.length && active[active.length - 1].endOffset <= position) {
            const range = active.pop()!;
            if (range.count > 0) used += range.endOffset - cursor;
            cursor = range.endOffset;
        }
        if (active.length && active[active.length - 1].count > 0) used += position - cursor;
        cursor = position;
    };
    for (const range of sorted) {
        advance(range.startOffset);
        active.push(range);
    }
    while (active.length) advance(active[active.length - 1].endOffset);
    return used;
}

// Optional Chromium-only profiling: emulation, not a claim about physical hardware.
test('cold login on throttled CPU/network and loaded JavaScript range coverage', async ({ page, request, context }, info) => {
    test.setTimeout(180_000);
    const actor = await createUser(request);
    const cdp = await context.newCDPSession(page);
    await cdp.send('Network.enable');
    await cdp.send('Network.setCacheDisabled', { cacheDisabled: true });
    await cdp.send('Network.emulateNetworkConditions', { offline: false, latency: 150, downloadThroughput: 200 * 1024, uploadThroughput: 75 * 1024 });
    await cdp.send('Emulation.setCPUThrottlingRate', { rate: 4 });
    await page.coverage.startJSCoverage({ resetOnNavigation: false });
    await page.goto('/login', { timeout: 60_000 });
    await expect(page.getByRole('heading', { name: 'Вход в ConnectHub', exact: true })).toBeVisible({ timeout: 30_000 });
    const timing = await page.evaluate(() => {
        const nav = performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming | undefined;
        return { domContentLoadedMs: nav?.domContentLoadedEventEnd, loadMs: nav?.loadEventEnd,
            paints: performance.getEntriesByType('paint').map(e => ({ name: e.name, ms: e.startTime })) };
    });
    await cdp.send('Emulation.setCPUThrottlingRate', { rate: 1 });
    await cdp.send('Network.emulateNetworkConditions', { offline: false, latency: 0, downloadThroughput: -1, uploadThroughput: -1 });
    await cdp.send('Network.setCacheDisabled', { cacheDisabled: false });
    await signIn(page, actor.login);
    for (const [path, title] of screens) { await openScreen(page, path, title); await waitForScreenData(page, path); }
    const coverage = (await page.coverage.stopJSCoverage()).filter(entry => /^https?:/.test(entry.url) && entry.url.startsWith(new URL(page.url()).origin));
    const stats = coverage.map(entry => ({
        url: entry.url,
        sourceCodeUnits: entry.source?.length ?? null,
        usedCodeUnits: usedCodeUnits(entry.functions.flatMap(fn => fn.ranges)),
    }));
    await info.attach('emulated-performance-and-js-coverage', { body: JSON.stringify({ throttle: { cpu: 4, latencyMs: 150, downloadKiBps: 200 }, timing, stats }, null, 2), contentType: 'application/json' });
    await cdp.detach();
});
