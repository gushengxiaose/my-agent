// Deterministic UI contract test; Node + Playwright, no AI/database required.
const { chromium } = require('playwright');
const { createServer } = require('node:http');
const { readFile, mkdir } = require('node:fs/promises');
const { resolve, extname, sep } = require('node:path');
const assert = require('node:assert/strict');

const root = resolve(__dirname, '../../src/main/resources/static');
const output = resolve(__dirname, '../../target/frontend-smoke');
const server = createServer(async (req, res) => {
    try {
        const path = new URL(req.url, 'http://localhost').pathname;
        const file = resolve(root, '.' + (path === '/' ? '/index.html' : path));
        if (!file.startsWith(root + sep)) { res.writeHead(403); return res.end(); }
        res.setHeader('Content-Type', { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
            '.css': 'text/css; charset=utf-8', '.gif': 'image/gif' }[extname(file)] || 'application/octet-stream');
        res.end(await readFile(file));
    } catch { res.writeHead(404); res.end(); }
});

(async () => {
    await mkdir(output, { recursive: true });
    await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
    const browser = await chromium.launch({ channel: process.env.PREVIEW_BROWSER === 'bundled' ? undefined : (process.env.PREVIEW_BROWSER || 'chrome'), headless: true });
    try {
        const page = await browser.newPage({ viewport: { width: 1440, height: 960 } });
        const errors = [];
        page.on('pageerror', error => errors.push(error.message));
        let due = [];
        let failDue = false;
        let current = 0;
        let session;
        let createBody;
        const ids = ['java-collection-2', 'redis-4'];
        const titles = ['HashMap 的底层结构是什么？', '缓存击穿、穿透和雪崩的区别？'];
        const question = i => ({ knowledgeId: ids[i], title: titles[i], questionText: titles[i],
            category: i ? 'Redis' : 'Java 集合', difficulty: '中等', followUp: false });
        const evaluation = { totalScore: 85, correctness: 90, completeness: 80, principleDepth: 85,
            expression: 85, scoreReason: '关键知识点覆盖完整', coveredKnowledgePoints: ['原理'],
            missingKnowledgePoints: [], misconceptions: [], suggestions: [], shortcomings: [],
            needsFollowUp: false, recommendedAnswer: '标准参考回答' };
        await page.route('**/api/**', async route => {
            const path = new URL(route.request().url()).pathname;
            const send = (body, status = 200) => route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) });
            if (path === '/api/conversations') return send([]);
            if (path === '/api/interview/reviews/due') return failDue
                ? send({ message: '复习查询暂不可用' }, 503) : send(due);
            if (path === '/api/interview/sessions') {
                assert.equal(route.request().postDataJSON().resumeContext, 'RabbitMQ 消费去重');
                current = 0;
                session = { id: 'mock-1', status: 'WAITING_FOR_ANSWER', trainingMode: 'MOCK_INTERVIEW',
                    totalQuestions: 2, answeredQuestions: 0, progressPercent: 0, currentQuestion: question(0) };
                return send(session);
            }
            if (path === '/api/interview/sessions/review') {
                createBody = route.request().postDataJSON();
                current = 0;
                session = { id: 'review-1', status: 'WAITING_FOR_ANSWER', trainingMode: 'DAILY_REVIEW',
                    totalQuestions: 2, answeredQuestions: 0, progressPercent: 0, currentQuestion: question(0) };
                return send(session);
            }
            if (path.endsWith('/answer')) {
                const completed = current === 1;
                session.answeredQuestions++;
                session.progressPercent = session.answeredQuestions * 50;
                session.status = completed ? 'COMPLETED' : 'WAITING_FOR_ANSWER';
                if (session.trainingMode === 'MOCK_INTERVIEW') {
                    return send({ session, canContinue: !completed, completed, retryRequired: false });
                }
                return send({ session, evaluation, canContinue: !completed, completed, review: { questionId: ids[current],
                    intervalDays: 6, nextReviewAt: '2026-09-23T03:00:00Z' } });
            }
            if (path.endsWith('/next')) { session.currentQuestion = question(++current); return send(session); }
            if (path.endsWith('/report')) {
                due = [];
                return send({ totalScore: 85, domainScores: { Java: 85 }, weakKnowledgePoints: [],
                    nextTrainingAdvice: '按下次复习时间继续训练',
                    turns: titles.map((questionText, index) => ({ questionText, sequenceNo: index + 1,
                        status: 'EVALUATED', userAnswer: '我的回答', evaluation })) });
            }
            return send({ message: 'Unexpected API: ' + path }, 500);
        });
        await page.goto(`http://127.0.0.1:${server.address().port}`);
        await page.locator('#openReviewButton').click();
        await page.waitForFunction(() => document.querySelector('#reviewDueCount').textContent.includes('当前没有到期'));
        assert.ok(await page.locator('#startReviewButton').isDisabled());
        console.log('PASS empty queue explains how to start and disables creation');
        await page.locator('#startInterviewButton').click();
        assert.ok(await page.locator('#interviewForm').isVisible());
        assert.ok(await page.locator('#reviewSetup').isHidden());
        await page.locator('#interviewResumeContext').fill('RabbitMQ 消费去重');
        await page.locator('#interviewForm button[type="submit"]').click();
        await page.locator('#interviewAnswerInput').fill('第一题回答');
        await page.locator('#submitInterviewAnswerButton').click();
        await page.locator('#nextInterviewButton').waitFor({ state: 'visible' });
        assert.ok(await page.locator('#interviewFeedback').isHidden());
        assert.ok(await page.locator('#interviewReport').isHidden());
        assert.ok(await page.locator('#interviewAnswerForm').isHidden());
        assert.equal(await page.locator('#interviewAnswerStatus').textContent(), '回答已提交。');
        await page.locator('#nextInterviewButton').click();
        await page.locator('#interviewAnswerInput').fill('第二题回答');
        await page.locator('#submitInterviewAnswerButton').click();
        await page.locator('#interviewReport').waitFor({ state: 'visible' });
        assert.equal(await page.locator('#reportTurns details').count(), 2);
        await page.locator('#reportTurns summary').first().click();
        assert.ok(await page.locator('#reportTurns details').first()
            .getByText('标准参考回答', { exact: true }).isVisible());
        console.log('PASS formal interview shows feedback only in the completed report');

        failDue = true;
        await page.locator('#openReviewButton').click();
        await page.waitForFunction(() => document.querySelector('#reviewDueCount').textContent.includes('暂不可用'));
        assert.ok(await page.locator('#startReviewButton').isDisabled());
        failDue = false;
        due = ids.map((id, i) => ({ question: { id, title: titles[i], category: i ? 'Redis' : 'Java 集合', difficult: '中等' },
            review: { nextReviewAt: '2026-09-17T03:00:00Z' }, overdueDays: 0 }));
        await page.locator('#openReviewButton').click();
        await page.waitForFunction(() => !document.querySelector('#startReviewButton').disabled);
        assert.equal(await page.locator('#reviewDueList li').count(), 2);
        console.log('PASS failed query recovers and displays due count and list');
        await page.screenshot({ path: resolve(output, 'review-queue.png') });
        await page.locator('#startReviewButton').click();
        await page.waitForSelector('#interviewActive:not([hidden])');
        assert.equal(createBody.limit, 2);
        assert.match(await page.locator('#interviewProgress').textContent(), /到期复习/);
        await page.locator('#interviewAnswerInput').fill('HashMap 使用数组、链表和红黑树。');
        await page.locator('#submitInterviewAnswerButton').click();
        await page.waitForFunction(() => document.querySelector('#reviewScheduleHint').textContent.includes('间隔 6 天'));
        assert.match(await page.locator('#reviewScheduleHint').textContent(), /下次复习/);
        console.log('PASS answer shows feedback and next review time');
        await page.screenshot({ path: resolve(output, 'review-feedback.png') });
        await page.locator('#nextInterviewButton').click();
        await page.waitForFunction(() => document.querySelector('#interviewQuestionTitle').textContent.includes('缓存'));
        await page.locator('#interviewAnswerInput').fill('分别解释击穿、穿透、雪崩和对应解决办法。');
        await page.locator('#submitInterviewAnswerButton').click();
        await page.waitForSelector('#interviewReport:not([hidden])');
        assert.equal(await page.locator('#reportTotalScore').textContent(), '85');
        console.log('PASS review advances to next planned question and completes report');
        await page.locator('#openReviewButton').click();
        await page.waitForFunction(() => document.querySelector('#reviewDueCount').textContent.includes('当前没有到期'));
        assert.ok(await page.locator('#startReviewButton').isDisabled());
        await page.setViewportSize({ width: 390, height: 844 });
        const box = await page.locator('#openReviewButton').boundingBox();
        assert.ok(box.x >= 0 && box.x + box.width <= 390);
        assert.deepEqual(errors, []);
        console.log('PASS completed review refreshes queue; mobile entry fits; no script errors');
    } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; }).finally(() => server.close());
