// Opt-in evaluator for an already running, explicitly configured application.
// /api/chat does not create conversations; requests may still incur model/embedding charges.
const { readFile, mkdir, writeFile } = require('node:fs/promises');
const { resolve } = require('node:path');

async function main() {
    if (process.env.RUN_REAL_MODEL_EVAL !== 'true') throw new Error('Set RUN_REAL_MODEL_EVAL=true to opt in to real API calls.');
    const base = new URL(process.env.EVAL_BASE_URL || 'http://127.0.0.1:8010');
    if (!['127.0.0.1', 'localhost', '[::1]'].includes(base.hostname)) throw new Error('Evaluation endpoint must be loopback.');
    const metadata = { chatModel: process.env.EVAL_CHAT_MODEL, embeddingModel: process.env.EVAL_EMBEDDING_MODEL,
        vectorCollection: process.env.EVAL_VECTOR_COLLECTION };
    if (Object.values(metadata).some(value => !value)) throw new Error('Set EVAL_CHAT_MODEL, EVAL_EMBEDDING_MODEL and EVAL_VECTOR_COLLECTION to document the actual running configuration.');
    const root = resolve(__dirname, '../..');
    const retrieval = JSON.parse(await readFile(resolve(root, 'src/test/resources/evaluation/agent-evaluation-cases.json'), 'utf8'))
        .filter(item => item.kind.startsWith('rag_'));
    const answerCases = JSON.parse(await readFile(resolve(root, 'src/test/resources/evaluation/answer-evaluation-cases.json'), 'utf8'));
    const statusResponse = await fetch(new URL('/api/rag/status', base), { signal: AbortSignal.timeout(10000) });
    const status = await statusResponse.json();
    if (!statusResponse.ok || !status.vectorReady) throw new Error('The running vector index is not ready; this is not a real vector evaluation.');
    const results = [];
    for (const item of [...retrieval, ...answerCases.map(item => ({ ...item, kind: 'answer' }))]) {
        const started = Date.now();
        try {
            const endpoint = new URL(item.kind === 'answer' ? '/api/chat' : '/api/rag/retrieve', base);
            if (item.kind !== 'answer') endpoint.searchParams.set('query', item.query);
            const options = { signal: AbortSignal.timeout(120000) };
            if (item.kind === 'answer') Object.assign(options, { method: 'POST',
                headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ message: item.query }) });
            const response = await fetch(endpoint, options);
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const body = await response.json();
            const ids = item.kind === 'answer' ? (body.references || []).map(ref => ref.id) : body.map(doc => doc.metadata.knowledgeId);
            const required = item.expectedKnowledgeIds || item.expectedReferenceIds || [];
            const alternatives = item.acceptableAlternativeIds || [];
            const forbidden = item.forbiddenKnowledgeIds || item.forbiddenReferenceIds || [];
            const facts = item.expectedFacts || [];
            const missingFacts = facts.filter(fact => !(body.answer || '').toLowerCase().includes(fact.toLowerCase()));
            const passed = required.every(id => ids.includes(id))
                && (!alternatives.length || alternatives.some(id => ids.includes(id)))
                && !forbidden.some(id => ids.includes(id))
                && (!item.expectedFirstId || item.expectedFirstId === ids[0])
                && (item.kind !== 'rag_boundary' || ids.length === 0) && missingFacts.length === 0;
            results.push({ id: item.id, kind: item.kind, query: item.query, ids, missingFacts,
                answer: body.answer, passed, durationMs: Date.now() - started });
        } catch (error) {
            results.push({ id: item.id, kind: item.kind, passed: false,
                error: error.name === 'TimeoutError' ? 'TIMEOUT' : 'REQUEST_FAILED', durationMs: Date.now() - started });
        }
    }
    const directory = resolve(root, 'target/evaluation'); await mkdir(directory, { recursive: true });
    const path = resolve(directory, 'real-model-evaluation-report.json');
    await writeFile(path, JSON.stringify({ date: new Date().toISOString(), datasetVersion: 'v3-20260928',
        configurationReportedByOperator: metadata,
        limitations: 'This measures the full API path, including lexical/answer fallbacks. It cannot prove every response used a live model. Facts are keyword checks, not expert grading.', results }, null, 2));
    const failed = results.filter(result => !result.passed);
    console.log(`${results.length - failed.length}/${results.length} passed; report: ${path}`);
    if (failed.length) process.exitCode = 1;
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
