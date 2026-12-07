// Browser-only contracts: no AI calls, database writes or production server.
const { chromium } = require('playwright');
const { createServer } = require('node:http');
const { readFile, mkdir } = require('node:fs/promises');
const { resolve, extname, sep } = require('node:path');
const assert = require('node:assert/strict');
const root = resolve(__dirname, '../../src/main/resources/static');
const output = resolve(__dirname, '../../target/frontend-smoke');
const server = createServer(async (req, res) => {
    const path = new URL(req.url, 'http://localhost').pathname;
    if (path.startsWith('/api/')) {
        res.setHeader('Content-Type', 'application/json'); return res.end('[]');
    }
    const file = resolve(root, '.' + (path === '/' ? '/index.html' : path));
    if (!file.startsWith(root + sep)) { res.writeHead(403); return res.end(); }
    try {
        res.setHeader('Content-Type', { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
            '.css': 'text/css; charset=utf-8' }[extname(file)] || 'application/octet-stream');
        res.end(await readFile(file));
    } catch { res.writeHead(404); res.end(); }
});
(async () => {
    await mkdir(output, { recursive: true });
    await new Promise(done => server.listen(0, '127.0.0.1', done));
    const browser = await chromium.launch({ headless: true,
        channel: process.env.PREVIEW_BROWSER === 'bundled' ? undefined : (process.env.PREVIEW_BROWSER || 'chrome') });
    try {
        const page = await browser.newPage();
        const errors = [];
        page.on('pageerror', error => errors.push(error.message));
        await page.goto(`http://127.0.0.1:${server.address().port}/?desktop=1`);
        await page.waitForFunction(() => typeof renderMessages === 'function');
        for (const width of [390, 780, 900]) {
            await page.setViewportSize({ width, height: 850 });
            if (width <= 780) {
                await page.waitForFunction(() => document.querySelector('#sidebar').getBoundingClientRect().right <= 0.5);
            }
            const geometry = await page.evaluate(() => {
                const panel = document.querySelector('.chat-panel').getBoundingClientRect();
                const top = document.querySelector('.topbar').getBoundingClientRect();
                const area = document.querySelector('#messageArea').getBoundingClientRect();
                const form = document.querySelector('#chatForm').getBoundingClientRect();
                return { x: panel.x, width: panel.width, right: form.right, bottom: form.bottom,
                    topBottom: top.bottom, contentTop: area.top, scrollWidth: document.documentElement.scrollWidth };
            });
            if (width <= 780) { assert.equal(geometry.x, 0); assert.equal(Math.round(geometry.width), width); }
            assert.ok(geometry.topBottom <= geometry.contentTop + 1, 'topbar must not cover message area');
            assert.ok(geometry.right <= width + 1 && geometry.bottom <= 850, 'composer must fit');
            assert.ok(geometry.scrollWidth <= width, 'no horizontal overflow');
            await page.screenshot({ path: resolve(output, `responsive-${width}.png`) });
        }
        console.log('PASS 390/780/900px layout, topbar and composer bounds');
        const answer = '**完整回答**\n' + '数组与链表原理。'.repeat(900) + '<img src=x onerror="window.xss=1">';
        const events = [];
        for (let i = 0; i < answer.length; i += 24) events.push(`event: answer\ndata: ${JSON.stringify({ content: answer.slice(i, i + 24) })}\n\n`);
        events.push('event: done\ndata: {"runId":"smoke","references":[]}\n\n');
        await page.route('**/mock-stream', route => route.fulfill({ contentType: 'text/event-stream', body: events.join('') }));
        const start = Date.now();
        const result = await page.evaluate(async () => {
            conversations = [{ id: 'local', mode: 'interview', title: '长历史', messages: [] }];
            activeConversationId = 'local';
            for (let i = 0; i < 100; i++) conversations[0].messages.push({ id: String(i), role: 'assistant', content: '**历史** ' + i });
            const pending = { id: 'pending', role: 'assistant', content: '', pending: true };
            conversations[0].messages.push(pending); renderMessages();
            const first = elements.messages.firstChild;
            await streamSseRequest('/mock-stream', '{}', 'application/json', pending);
            return { preserved: first === elements.messages.firstChild, count: elements.messages.children.length,
                length: pending.content.length, formatted: elements.messages.lastChild.querySelectorAll('strong').length,
                xss: window.xss || 0 };
        });
        assert.equal(result.preserved, true); assert.equal(result.count, 101);
        assert.equal(result.length, answer.length); assert.ok(result.formatted > 0); assert.equal(result.xss, 0);
        assert.ok(Date.now() - start < 5000, 'answer must not wait for artificial per-character animation');
        console.log('PASS long answer displays without artificial delay; 100 history nodes retained; Markdown remains escaped');
        await page.evaluate(() => {
            interviewSession = { status: 'WAITING_FOR_ANSWER', currentQuestion: { followUp: false } };
            renderInterviewEvaluation({ source: 'FALLBACK', totalScore: 60, needsFollowUp: true });
        });
        assert.equal(await page.locator('#nextInterviewButton').isHidden(), true);
        assert.match(await page.locator('#scoreReason').textContent(), /未计入学习记录/);
        assert.match(await page.locator('#followUpHint').textContent(), /重新提交/);
        console.log('PASS fallback scoring exposes retry and prevents advancing');
        await page.evaluate(async () => {
            const NativeXhr = window.XMLHttpRequest;
            let captured;
            window.XMLHttpRequest = function () {
                captured = this; this.open = () => {}; this.setRequestHeader = () => {};
                this.send = () => setTimeout(() => this.ontimeout(), 0);
            };
            try {
                await streamSseRequest('/timeout', '{}', 'application/json', {});
                throw new Error('Expected timeout');
            } catch (error) {
                if (!error.message.includes('超时')) throw error;
                if (captured.timeout !== 125000 || activeStreamRequest !== null) throw new Error('Timeout cleanup failed');
            } finally { window.XMLHttpRequest = NativeXhr; }
        });
        console.log('PASS request timeout releases client state');
        assert.deepEqual(errors, []);
    } finally { await browser.close(); await new Promise(done => server.close(done)); }
})().catch(error => { console.error(error); server.close(); process.exitCode = 1; });
