// Local-model evaluation: real Ollama (qwen3:4b + bge-m3) + Qdrant, no cloud API.
// Requires the app running with `local` profile at http://127.0.0.1:8010.
const { readFile, mkdir, writeFile } = require('node:fs/promises');
const { resolve } = require('node:path');

async function main() {
    const base = new URL(process.env.EVAL_BASE_URL || 'http://127.0.0.1:8010');
    const root = resolve(__dirname, '../..');

    const ragCases = JSON.parse(await readFile(resolve(root, 'src/test/resources/evaluation/agent-evaluation-cases.json'), 'utf8'))
        .filter(item => item.kind.startsWith('rag_'));
    const answerCases = JSON.parse(await readFile(resolve(root, 'src/test/resources/evaluation/answer-evaluation-cases.json'), 'utf8'));

    const statusResponse = await fetch(new URL('/api/rag/status', base), { signal: AbortSignal.timeout(10000) });
    const status = await statusResponse.json();
    if (!statusResponse.ok || !status.vectorReady) {
        throw new Error('Vector index not ready; refusing to run a non-vector evaluation.');
    }

    const results = [];
    const startedAll = Date.now();

    // 1) RAG retrieval recall
    for (const item of ragCases) {
        const started = Date.now();
        try {
            const endpoint = new URL('/api/rag/retrieve', base);
            endpoint.searchParams.set('query', item.query);
            const response = await fetch(endpoint, { signal: AbortSignal.timeout(60000) });
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const docs = await response.json();
            const ids = docs.map(doc => doc.metadata.knowledgeId || doc.id);
            const required = item.expectedKnowledgeIds || [];
            const alternatives = item.acceptableAlternativeIds || [];
            const forbidden = item.forbiddenKnowledgeIds || [];
            const passed = required.every(id => ids.includes(id))
                && (!alternatives.length || alternatives.some(id => ids.includes(id)))
                && !forbidden.some(id => ids.includes(id))
                && (!item.expectedFirstId || item.expectedFirstId === ids[0])
                && (item.kind !== 'rag_boundary' || ids.length === 0);
            results.push({ id: item.id, kind: item.kind, query: item.query, topIds: ids.slice(0, 5),
                passed, durationMs: Date.now() - started });
        } catch (error) {
            results.push({ id: item.id, kind: item.kind, passed: false,
                error: error.name === 'TimeoutError' ? 'TIMEOUT' : 'REQUEST_FAILED', durationMs: Date.now() - started });
        }
    }

    // 2) Answer generation via /api/chat (local qwen3:4b + RAG)
    for (const item of answerCases) {
        const started = Date.now();
        try {
            const response = await fetch(new URL('/api/chat', base), {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ message: item.query }),
                signal: AbortSignal.timeout(120000)
            });
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const body = await response.json();
            const ids = (body.references || []).map(ref => ref.id);
            const required = item.expectedReferenceIds || [];
            const forbidden = item.forbiddenReferenceIds || [];
            const facts = item.expectedFacts || [];
            const answer = body.answer || '';
            const missingFacts = facts.filter(f => !answer.toLowerCase().includes(f.toLowerCase()));
            const passed = required.every(id => ids.includes(id))
                && !forbidden.some(id => ids.includes(id))
                && missingFacts.length === 0;
            results.push({ id: item.id, kind: 'answer', query: item.query, topIds: ids.slice(0, 5),
                missingFacts, answer: answer.slice(0, 200), passed, durationMs: Date.now() - started });
        } catch (error) {
            results.push({ id: item.id, kind: 'answer', passed: false,
                error: error.name === 'TimeoutError' ? 'TIMEOUT' : 'REQUEST_FAILED', durationMs: Date.now() - started });
        }
    }

    const directory = resolve(root, 'target/evaluation');
    await mkdir(directory, { recursive: true });
    const path = resolve(directory, 'local-model-evaluation-report.json');
    const passed = results.filter(r => r.passed).length;
    const byKind = {};
    for (const r of results) {
        const k = r.kind.startsWith('rag_boundary') ? 'rag_boundary' : (r.kind.startsWith('rag') ? 'rag_recall' : 'answer');
        byKind[k] = byKind[k] || { total: 0, passed: 0 };
        byKind[k].total++; if (r.passed) byKind[k].passed++;
    }
    await writeFile(path, JSON.stringify({
        date: new Date().toISOString(),
        configuration: { chat: 'ollama/qwen3:4b', embedding: 'ollama/bge-m3', vector: 'qdrant',
            base: base.toString(), totalDurationMs: Date.now() - startedAll },
        limitations: 'Facts are keyword checks; recall is measured against deterministic gold IDs. '
            + 'This validates the local-model + local-vector full path, not expert grading.',
        summary: { total: results.length, passed, byKind }, results
    }, null, 2));

    console.log(`\n=== LOCAL MODEL EVALUATION ===`);
    console.log(`Total: ${results.length}, Passed: ${passed}`);
    for (const [k, v] of Object.entries(byKind)) {
        console.log(`  ${k}: ${v.passed}/${v.total} passed`);
    }
    console.log(`Report: ${path}`);
    if (passed < results.length) process.exitCode = 1;
}

main().catch(error => { console.error(error.message); process.exitCode = 1; });
