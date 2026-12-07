// Run with Node.js and Playwright available on NODE_PATH. No real AI or database is used.
const { chromium } = require('playwright');
const { createServer } = require('node:http');
const { readFile, mkdir } = require('node:fs/promises');
const { join, resolve, extname } = require('node:path');
const { Readable } = require('node:stream');
const assert = require('node:assert/strict');

const root = resolve(__dirname, '../../src/main/resources/static');
const output = resolve(__dirname, '../../target/frontend-smoke');
const conversations = new Map();
let counter = 0;
const server = createServer(async (req, res) => {
    try {
        const path = new URL(req.url, 'http://localhost').pathname;
        const json = value => { res.setHeader('Content-Type', 'application/json'); res.end(JSON.stringify(value)); };
        if (path === '/api/conversations') {
            if (req.method === 'POST') {
                const chunks = [];
                for await (const chunk of req) chunks.push(chunk);
                const body = JSON.parse(Buffer.concat(chunks));
                const item = { id: `conversation-${++counter}`, title: body.title || '附件预览验证',
                    mode: 'interview', updatedAt: new Date().toISOString(), messages: [] };
                conversations.set(item.id, item);
                return json(item);
            }
            if (req.method === 'DELETE') { conversations.clear(); res.writeHead(204); return res.end(); }
            return json([...conversations.values()]);
        }
        if (path.startsWith('/api/conversations/')) {
            const id = path.split('/')[3];
            if (req.method === 'DELETE') { conversations.delete(id); res.writeHead(204); return res.end(); }
            return json(conversations.get(id));
        }
        if (path === '/api/attachments/analyze/stream') {
            const request = new Request('http://localhost' + path,
                { method: 'POST', headers: req.headers, body: Readable.toWeb(req), duplex: 'half' });
            const form = await request.formData();
            const file = form.get('file');
            const instruction = form.get('instruction');
            const conversation = conversations.get(form.get('conversationId'));
            const runId = `run-${++counter}`;
            conversation.messages.push(
                { id: ++counter, role: 'user', content: `[附件：${file.name}]${instruction ? '\n' + instruction : ''}` },
                { id: ++counter, role: 'assistant', content: '附件分析完成。', runId, references: [], aiGenerated: true }
            );
            res.setHeader('Content-Type', 'text/event-stream');
            res.end('event: done\ndata: ' + JSON.stringify({ runId, answer: '附件分析完成。',
                extractedTextPreview: '这里是 Word 附件的提取摘要。', references: [], aiGenerated: true }) + '\n\n');
            return;
        }
        const file = resolve(root, '.' + (path === '/' ? '/index.html' : path));
        if (!file.startsWith(root + require('node:path').sep)) { res.writeHead(403); return res.end(); }
        const mime = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
            '.css': 'text/css; charset=utf-8', '.gif': 'image/gif' }[extname(file)] || 'application/octet-stream';
        res.setHeader('Content-Type', mime);
        res.end(await readFile(file));
    } catch (error) { res.writeHead(500); res.end(String(error)); }
});

(async () => {
    await mkdir(output, { recursive: true });
    await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
    const browser = await chromium.launch({ headless: true,
        channel: process.env.PREVIEW_BROWSER === 'bundled' ? undefined : (process.env.PREVIEW_BROWSER || 'msedge') });
    try {
        const context = await browser.newContext({ viewport: { width: 1500, height: 950 } });
        const page = await context.newPage();
        const errors = [];
        page.on('pageerror', error => errors.push(error.message));
        await page.goto(`http://127.0.0.1:${server.address().port}`);
        await page.waitForSelector('#emptyState:not(.hidden)');
        const check = async (condition, message) => { assert.ok(await condition(), message); console.log('PASS ' + message); };
        const upload = async file => page.locator('#attachmentInput').setInputFiles(file);
        const send = async text => {
            await page.locator('#messageInput').fill(text);
            await page.locator('#sendButton').click();
            await page.waitForFunction(() => !document.querySelector('#sendButton').disabled);
        };
        const visible = selector => () => page.locator(selector).isVisible();

        // A real screenshot makes a valid image fixture without relying on local personal files.
        const png = await page.screenshot();
        await upload({ name: 'Java 后端岗位.png', mimeType: 'image/png', buffer: png });
        await page.locator('#attachmentName .attachment-card').click();
        await check(visible('.attachment-preview-image'), 'draft image opens in sidebar');
        await page.keyboard.press('Escape');
        await check(() => page.locator('#attachmentPreview').isHidden(), 'Escape closes preview');
        await send('根据岗位要求推荐面试题');
        await check(visible('#messages .attachment-card-image'), 'sent image renders as thumbnail');
        await check(() => page.locator('#messages .user .bubble').textContent().then(x => x === '根据岗位要求推荐面试题'),
            'instruction remains separate from attachment');
        await page.reload();
        await page.locator('#messages .attachment-card-image').click();
        await check(visible('.attachment-preview-image'), 'image restored from local cache after reload');
        await page.screenshot({ path: join(output, 'image-preview.png') });
        await page.locator('#attachmentPreviewClose').click();

        // Minimal valid PDF with correct xref offsets.
        const pdfText = 'BT /F1 18 Tf 30 340 Td (Java Interview Resume) Tj ET';
        const objects = ['<< /Type /Catalog /Pages 2 0 R >>', '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
            '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>',
            `<< /Length ${pdfText.length} >>\nstream\n${pdfText}\nendstream`,
            '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>'];
        let pdf = '%PDF-1.4\n';
        const offsets = [0];
        objects.forEach((object, i) => { offsets.push(Buffer.byteLength(pdf)); pdf += `${i + 1} 0 obj\n${object}\nendobj\n`; });
        const start = Buffer.byteLength(pdf);
        pdf += 'xref\n0 6\n0000000000 65535 f \n' + offsets.slice(1).map(x => String(x).padStart(10, '0') + ' 00000 n \n').join('');
        pdf += `trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n${start}\n%%EOF`;
        await upload({ name: '陈泳-简历.pdf', mimeType: 'application/pdf', buffer: Buffer.from(pdf) });
        await send('请根据简历推荐问题');
        await page.getByRole('button', { name: '预览附件：陈泳-简历.pdf', exact: true }).click();
        await check(visible('.attachment-preview-pdf'), 'PDF uses embedded original-file preview');
        await check(() => page.locator('#attachmentPreviewDownload').getAttribute('download').then(x => x === '陈泳-简历.pdf'),
            'download keeps original filename');
        // Let the browser's native PDF renderer finish painting for the visual artifact.
        await page.waitForTimeout(1500);
        await page.screenshot({ path: join(output, 'pdf-preview.png') });
        await page.locator('#attachmentPreviewText').click();
        await check(visible('#attachmentPreviewContent pre'), 'PDF can switch to extracted text');
        await page.locator('#attachmentPreviewText').click();
        await check(visible('.attachment-preview-pdf'), 'PDF can switch back to original');
        await page.locator('#attachmentPreviewClose').click();

        await page.goto(`http://127.0.0.1:${server.address().port}/?desktop=1`);
        await page.getByRole('button', { name: '预览附件：陈泳-简历.pdf', exact: true }).click();
        await check(() => page.locator('#attachmentPreviewHint').textContent().then(x => x === 'PDF 内容摘要'),
            'desktop mode uses PDF text fallback');
        await page.locator('#attachmentPreviewClose').click();
        await page.goto(`http://127.0.0.1:${server.address().port}`);

        const unsafe = '# Redis 八股\n<script>window.previewInjected=true</script>\n缓存击穿与缓存雪崩';
        await upload({ name: 'Redis-复习.md', mimeType: 'text/markdown', buffer: Buffer.from(unsafe) });
        await page.locator('#attachmentName .attachment-card').click();
        await check(() => page.locator('#attachmentPreviewContent pre').textContent().then(x => x === unsafe), 'text rendered literally');
        await check(() => page.evaluate(() => !window.previewInjected), 'uploaded text cannot execute scripts');
        await send('');
        await page.getByRole('button', { name: '预览附件：Redis-复习.md', exact: true }).click();
        await page.waitForSelector('#attachmentPreviewContent pre');
        await page.setViewportSize({ width: 390, height: 844 });
        await check(() => page.locator('#attachmentPreview').boundingBox().then(box => box.x >= 0 && box.x + box.width <= 391),
            'mobile preview fits viewport');
        await page.screenshot({ path: join(output, 'mobile-preview.png') });
        await page.setViewportSize({ width: 1500, height: 950 });
        await page.locator('#attachmentPreviewClose').click();

        await upload({ name: '面试笔记.docx', mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', buffer: Buffer.from('mock docx') });
        await send('提取知识点');
        await page.getByRole('button', { name: '预览附件：面试笔记.docx', exact: true }).click();
        await check(() => page.locator('#attachmentPreviewContent').textContent().then(x => x.includes('这里是 Word 附件的提取摘要。')),
            'Word preview displays extracted summary');
        await page.locator('#attachmentPreviewClose').click();

        // Old server history has no original blob: a usable card with an honest fallback.
        const first = [...conversations.values()][0];
        first.messages.push({ id: ++counter, role: 'user', content: '[附件：历史简历.pdf]\n旧消息' });
        await page.reload();
        await page.getByRole('button', { name: '预览附件：历史简历.pdf', exact: true }).click();
        await check(() => page.locator('#attachmentPreviewContent').textContent().then(x => x.includes('未保存在当前浏览器')),
            'legacy file clearly reports missing original');
        await page.locator('#attachmentPreviewClose').click();

        await upload({ name: '待移除.txt', mimeType: 'text/plain', buffer: Buffer.from('draft') });
        await page.locator('#attachmentName .attachment-card').click();
        await page.locator('#attachmentRemove').click();
        await check(() => page.locator('#attachmentSelection').isHidden(), 'removing draft clears card');
        await check(() => page.locator('#attachmentPreview').isHidden(), 'removing draft closes preview');

        page.once('dialog', dialog => dialog.accept());
        await page.locator('#clearHistoryButton').click();
        await page.waitForSelector('#emptyState:not(.hidden)');
        const cachedCount = await page.evaluate(() => new Promise((resolve, reject) => {
            const request = indexedDB.open('my-agent-attachment-previews', 1);
            request.onsuccess = () => {
                const db = request.result;
                const count = db.transaction('attachments').objectStore('attachments').count();
                count.onsuccess = () => { resolve(count.result); db.close(); };
                count.onerror = () => reject(count.error);
            };
        }));
        assert.equal(cachedCount, 0);
        console.log('PASS clearing conversation history deletes cached originals');
        assert.deepEqual(errors, []);
        console.log('PASS no browser JavaScript errors');
    } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; })
    .finally(() => server.close());
