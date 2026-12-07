const DEFAULT_MODE = "interview";
const DESKTOP_MODE = new URLSearchParams(window.location.search).get("desktop") === "1";
const SIDEBAR_WIDTH_KEY = "my-agent.sidebar-width";
const HISTORY_GROUPS_KEY = "my-agent.history-groups";
const SIDEBAR_MIN_WIDTH = 220;
const SIDEBAR_MAX_WIDTH = 480;
const EMOJI_FALLBACKS = [
    { emoji: "⚠️", symbol: "▲", label: "警告", className: "warning" },
    { emoji: "🔹", symbol: "◆", label: "重点", className: "diamond" },
    { emoji: "🔸", symbol: "◇", label: "重点", className: "diamond" },
    { emoji: "💡", symbol: "✦", label: "提示", className: "tip" },
    { emoji: "✅", symbol: "✓", label: "正确", className: "success" },
    { emoji: "📌", symbol: "•", label: "要点", className: "pin" },
    { emoji: "🔍", symbol: "⌕", label: "检索", className: "search" },
    { emoji: "🌟", symbol: "★", label: "亮点", className: "star" },
    { emoji: "⚠", symbol: "▲", label: "警告", className: "warning" },
    { emoji: "😊", symbol: "☺", label: "微笑", className: "smile" },
    { emoji: "👍", symbol: "+1", label: "赞同", className: "like" },
    { emoji: "👇", symbol: "↓", label: "注意下方", className: "down" },
    { emoji: "❌", symbol: "×", label: "错误", className: "error" },
    { emoji: "❗", symbol: "!", label: "重要", className: "important" },
    { emoji: "⭕", symbol: "○", label: "说明", className: "circle" },
    { emoji: "✔️", symbol: "✓", label: "完成", className: "success" },
    { emoji: "➡️", symbol: "→", label: "下一步", className: "arrow" },
    { emoji: "⬆️", symbol: "↑", label: "向上", className: "arrow" },
    { emoji: "⬇️", symbol: "↓", label: "向下", className: "arrow" },
    { emoji: "🎯", symbol: "◎", label: "目标", className: "target" },
    { emoji: "🧠", symbol: "◉", label: "理解", className: "brain" },
    { emoji: "🚀", symbol: ">>", label: "推进", className: "rocket" },
    { emoji: "🔥", symbol: "!", label: "热点", className: "fire" },
    { emoji: "💬", symbol: "...", label: "对话", className: "chat" },
    { emoji: "📝", symbol: "✎", label: "记录", className: "note" },
    { emoji: "📚", symbol: "▤", label: "资料", className: "books" },
    { emoji: "🔗", symbol: "↗", label: "链接", className: "link" },
    { emoji: "⚙️", symbol: "*", label: "配置", className: "settings" },
    { emoji: "🎉", symbol: "*", label: "完成", className: "celebrate" }
];
const MODE_META = {
    interview: {
        label: "Java 面试",
        subtitle: "优先检索本地题库，未命中时由千问回答",
        placeholder: "输入你的 Java 面试问题..."
    },
    general: {
        label: "普通对话",
        subtitle: "由千问模型回答",
        placeholder: "和 my-agent 聊点什么..."
    }
};

document.documentElement.classList.toggle("desktop-webview", DESKTOP_MODE);

const elements = {
    sidebar: document.querySelector("#sidebar"),
    sidebarBackdrop: document.querySelector("#sidebarBackdrop"),
    sidebarClose: document.querySelector("#sidebarClose"),
    menuButton: document.querySelector("#menuButton"),
    newChatButton: document.querySelector("#newChatButton"),
    clearHistoryButton: document.querySelector("#clearHistoryButton"),
    historyList: document.querySelector("#historyList"),
    sidebarResizer: document.querySelector("#sidebarResizer"),
    startInterviewButton: document.querySelector("#startInterviewButton"),
    openReviewButton: document.querySelector("#openReviewButton"),
    reviewSetup: document.querySelector("#reviewSetup"),
    reviewForm: document.querySelector("#reviewForm"),
    reviewDueCount: document.querySelector("#reviewDueCount"),
    reviewDueList: document.querySelector("#reviewDueList"),
    reviewLimit: document.querySelector("#reviewLimit"),
    startReviewButton: document.querySelector("#startReviewButton"),
    reviewScheduleHint: document.querySelector("#reviewScheduleHint"),
    trainingSetupTitle: document.querySelector("#trainingSetupTitle"),
    trainingSetupDescription: document.querySelector("#trainingSetupDescription"),
    interviewWorkspace: document.querySelector("#interviewWorkspace"),
    interviewSetup: document.querySelector("#interviewSetup"),
    interviewActive: document.querySelector("#interviewActive"),
    interviewForm: document.querySelector("#interviewForm"),
    interviewRole: document.querySelector("#interviewRole"),
    interviewDirection: document.querySelector("#interviewDirection"),
    interviewResumeContext: document.querySelector("#interviewResumeContext"),
    interviewDifficulty: document.querySelector("#interviewDifficulty"),
    interviewTotalQuestions: document.querySelector("#interviewTotalQuestions"),
    interviewProgress: document.querySelector("#interviewProgress"),
    interviewProgressBar: document.querySelector("#interviewProgressBar"),
    interviewQuestionMeta: document.querySelector("#interviewQuestionMeta"),
    interviewQuestionTitle: document.querySelector("#interviewQuestionTitle"),
    interviewQuestionText: document.querySelector("#interviewQuestionText"),
    interviewAnswerForm: document.querySelector("#interviewAnswerForm"),
    interviewAnswerInput: document.querySelector("#interviewAnswerInput"),
    submitInterviewAnswerButton: document.querySelector("#submitInterviewAnswerButton"),
    interviewFeedback: document.querySelector("#interviewFeedback"),
    interviewScore: document.querySelector("#interviewScore"),
    interviewScoreGrid: document.querySelector("#interviewScoreGrid"),
    scoreReason: document.querySelector("#scoreReason"),
    coveredKnowledge: document.querySelector("#coveredKnowledge"),
    missingKnowledge: document.querySelector("#missingKnowledge"),
    interviewShortcomings: document.querySelector("#interviewShortcomings"),
    interviewRecommendedAnswer: document.querySelector("#interviewRecommendedAnswer"),
    interviewMisconceptions: document.querySelector("#interviewMisconceptions"),
    interviewSuggestions: document.querySelector("#interviewSuggestions"),
    followUpProgress: document.querySelector("#followUpProgress"),
    followUpHint: document.querySelector("#followUpHint"),
    nextInterviewButton: document.querySelector("#nextInterviewButton"),
    finishInterviewButton: document.querySelector("#finishInterviewButton"),
    interviewReport: document.querySelector("#interviewReport"),
    reportTotalScore: document.querySelector("#reportTotalScore"),
    reportDomainScores: document.querySelector("#reportDomainScores"),
    reportWeakPoints: document.querySelector("#reportWeakPoints"),
    reportAdvice: document.querySelector("#reportAdvice"),
    conversationTitle: document.querySelector("#conversationTitle"),
    conversationSubtitle: document.querySelector("#conversationSubtitle"),
    modeButtons: [...document.querySelectorAll("[data-mode]")],
    messageArea: document.querySelector("#messageArea"),
    emptyState: document.querySelector("#emptyState"),
    messages: document.querySelector("#messages"),
    suggestions: document.querySelector("#suggestions"),
    petButton: document.querySelector("#petButton"),
    form: document.querySelector("#chatForm"),
    input: document.querySelector("#messageInput"),
    attachmentInput: document.querySelector("#attachmentInput"),
    attachmentButton: document.querySelector("#attachmentButton"),
    attachmentSelection: document.querySelector("#attachmentSelection"),
    attachmentName: document.querySelector("#attachmentName"),
    attachmentRemove: document.querySelector("#attachmentRemove"),
    sendButton: document.querySelector("#sendButton"),
    toast: document.querySelector("#toast")
};

let conversations = [];
let activeConversationId = null;
let selectedMode = DEFAULT_MODE;
let isSending = false;
let toastTimer;
let sidebarResizeState = null;
let collapsedHistoryGroups = loadCollapsedHistoryGroups();
let interviewSession = null;
let interviewOpen = false;
let interviewSubmitting = false;
let pendingAttachment = null;
let reviewLoadVersion = 0;
const messageViews = new WeakMap();
let activeStreamRequest = null;
window.addEventListener("beforeunload", () => { if (activeStreamRequest) activeStreamRequest.abort(); });

async function requestJson(url, options = {}) {
    const response = await fetch(url, options);
    if (response.status === 204) {
        return null;
    }

    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
        const detail = body.detail || body.message || `请求失败（${response.status}）`;
        throw new Error(detail);
    }
    return body;
}

async function initialize() {
    try {
        const summaries = await requestJson("/api/conversations");
        conversations = summaries.map(conversation => ({
            ...conversation,
            messages: []
        }));

        if (conversations.length > 0) {
            activeConversationId = conversations[0].id;
            selectedMode = conversations[0].mode ?? DEFAULT_MODE;
            await loadConversationMessages(conversations[0]);
        }
        render();
    } catch (error) {
        render();
        showToast("无法读取聊天记录，请检查 MySQL 和后端服务");
        console.error(error);
    }
}

async function loadConversationMessages(conversation) {
    const detail = await requestJson(`/api/conversations/${conversation.id}`);
    Object.assign(conversation, detail);
    conversation.messages = Array.isArray(detail.messages) ? detail.messages : [];
    AttachmentPreview.release();
    await AttachmentPreview.hydrate(conversation);
    renderPendingAttachment();
}

function currentConversation() {
    return conversations.find(item => item.id === activeConversationId) ?? null;
}

function startNewConversation() {
    AttachmentPreview.close(false);
    closeInterviewWorkspace();
    activeConversationId = null;
    selectedMode = DEFAULT_MODE;
    render();
    closeSidebar();
    elements.input.focus();
}

function openInterviewWorkspace(mode = "MOCK_INTERVIEW") {
    if (isSending || interviewSubmitting) {
        showToast("请等待当前请求完成");
        return;
    }
    AttachmentPreview.close(false);
    if (interviewSession && interviewSession.status !== "COMPLETED") {
        showToast("请先完成或结束当前训练");
        return;
    }
    interviewSession = null;
    interviewOpen = true;
    elements.reviewSetup.hidden = mode !== "DAILY_REVIEW";
    elements.interviewForm.hidden = mode === "DAILY_REVIEW";
    elements.trainingSetupTitle.textContent = mode === "DAILY_REVIEW" ? "今日复习" : "开始一场 Java 面试";
    elements.trainingSetupDescription.textContent = mode === "DAILY_REVIEW"
        ? "只安排已到期的题目，优先复习逾期较久的内容。先独立回答，再查看评价和下次复习时间。"
        : "选择目标岗位和训练范围。面试结束后，可在报告中查看评分和逐题反馈。";
    clearInterviewEvaluation();
    elements.emptyState.classList.add("hidden");
    elements.messages.classList.remove("visible");
    elements.interviewWorkspace.hidden = false;
    renderInterviewWorkspace();
    if (mode === "DAILY_REVIEW") loadDueReviews();
}

async function loadDueReviews() {
    const version = ++reviewLoadVersion;
    elements.startReviewButton.disabled = true;
    elements.reviewDueList.replaceChildren();
    elements.reviewDueCount.textContent = "正在查询到期题目…";
    try {
        const cards = await requestJson("/api/interview/reviews/due");
        if (version !== reviewLoadVersion) return;
        elements.reviewDueCount.textContent = cards.length
            ? `当前到期 ${cards.length} 题（包含逾期题目），本次最多复习 20 题。`
            : "当前没有到期题目。先完成一次正式面试，首次复习会安排在答题的 1 天后。";
        cards.forEach(card => {
            const item = document.createElement("li");
            const name = document.createElement("strong");
            name.textContent = card.question.title;
            const detail = document.createElement("span");
            detail.textContent = `${card.question.category} · ${card.question.difficult} · 应复习：${new Date(card.review.nextReviewAt).toLocaleString()}`;
            item.append(name, detail);
            elements.reviewDueList.append(item);
        });
        elements.startReviewButton.disabled = !cards.length;
        elements.reviewLimit.max = String(Math.max(1, Math.min(20, cards.length)));
        elements.reviewLimit.value = String(Math.max(1, Math.min(5, cards.length)));
    } catch (error) {
        if (version === reviewLoadVersion) elements.reviewDueCount.textContent = error.message || "获取到期题目失败，请重新打开今日复习。";
    }
}

async function createReview(event) {
    event.preventDefault();
    if (interviewSubmitting) return;
    interviewSubmitting = true;
    elements.startReviewButton.disabled = true;
    try {
        interviewSession = await requestJson("/api/interview/sessions/review", {
            method: "POST", headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ limit: Number(elements.reviewLimit.value) })
        });
        clearInterviewEvaluation();
        renderInterviewWorkspace();
    } catch (error) {
        showToast(error.message || "创建复习失败");
        await loadDueReviews();
    } finally {
        interviewSubmitting = false;
    }
}

function closeInterviewWorkspace() {
    reviewLoadVersion++;
    interviewOpen = false;
    interviewSession = null;
    elements.interviewWorkspace.hidden = true;
    clearInterviewEvaluation();
    renderMessages();
}

async function createInterview(event) {
    event.preventDefault();
    if (interviewSubmitting) return;
    interviewSubmitting = true;
    try {
        interviewSession = await requestJson("/api/interview/sessions", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                targetRole: elements.interviewRole.value.trim(),
                direction: elements.interviewDirection.value.trim(),
                difficulty: elements.interviewDifficulty.value,
                totalQuestions: Number(elements.interviewTotalQuestions.value),
                resumeContext: elements.interviewResumeContext.value.trim()
            })
        });
        renderInterviewWorkspace();
    } catch (error) {
        showToast(error.message || "创建面试失败");
    } finally {
        interviewSubmitting = false;
    }
}

async function submitInterviewAnswer(event) {
    event.preventDefault();
    if (!interviewSession || interviewSubmitting) return;
    const answer = elements.interviewAnswerInput.value.trim();
    if (!answer) return;
    interviewSubmitting = true;
    elements.submitInterviewAnswerButton.disabled = true;
    try {
        const result = await requestJson(`/api/interview/sessions/${interviewSession.id}/answer`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ answer })
        });
        interviewSession = result.session;
        const dailyReview = interviewSession.trainingMode === "DAILY_REVIEW";
        const retryRequired = result.retryRequired ?? (result.evaluation?.source === "FALLBACK");
        if (dailyReview && result.evaluation) {
            renderInterviewEvaluation(result.evaluation);
            elements.reviewScheduleHint.textContent = retryRequired
                ? "模型评分暂不可用，当前为参考估分，未更新掌握度或复习计划。可修改答案后重新提交。"
                : result.review
                ? `下次复习：${new Date(result.review.nextReviewAt).toLocaleString()} · 间隔 ${result.review.intervalDays} 天。追问和提前练习不会推进复习计划。`
                : "追问用于补足本题知识点，本次不重复更新复习计划。";
        }
        const answerStatus = document.querySelector("#interviewAnswerStatus");
        answerStatus.hidden = dailyReview || result.completed;
        answerStatus.textContent = retryRequired ? "暂时无法处理本次回答，请重新提交。" : "回答已提交。";
        elements.nextInterviewButton.hidden = !result.canContinue || retryRequired;
        elements.nextInterviewButton.textContent = dailyReview && interviewSession.status === "FOLLOW_UP"
            ? "开始追问" : "继续下一题";
        elements.interviewAnswerForm.hidden = !retryRequired;
        renderInterviewWorkspace();
        if (result.completed) {
            await loadInterviewReport();
            renderInterviewWorkspace();
        }
    } catch (error) {
        showToast(error.message || (interviewSession?.status === "COMPLETED" ? "加载面试报告失败" : "提交回答失败"));
    } finally {
        interviewSubmitting = false;
        elements.submitInterviewAnswerButton.disabled = false;
    }
}

async function nextInterviewQuestion() {
    if (!interviewSession || interviewSubmitting) return;
    interviewSubmitting = true;
    const nextButton = elements.nextInterviewButton;
    const buttonLabel = nextButton.textContent;
    nextButton.disabled = true;
    nextButton.textContent = "正在准备下一题…";
    try {
        interviewSession = await requestJson(`/api/interview/sessions/${interviewSession.id}/next`, { method: "POST" });
        clearInterviewEvaluation();
        renderInterviewWorkspace();
        if (interviewSession.status === "COMPLETED") {
            await loadInterviewReport();
            renderInterviewWorkspace();
        }
    } catch (error) {
        showToast(error.message || "获取下一题失败");
    } finally {
        nextButton.disabled = false;
        nextButton.textContent = buttonLabel;
        interviewSubmitting = false;
    }
}

async function finishInterview() {
    if (!interviewSession || interviewSubmitting) return;
    interviewSubmitting = true;
    try {
        if (interviewSession.status !== "COMPLETED") {
            interviewSession = await requestJson(`/api/interview/sessions/${interviewSession.id}/finish`, { method: "POST" });
            elements.nextInterviewButton.hidden = true;
            document.querySelector("#interviewAnswerStatus").hidden = true;
            renderInterviewWorkspace();
        }
        await loadInterviewReport();
        renderInterviewWorkspace();
    } catch (error) {
        showToast(error.message || "生成面试报告失败");
    } finally {
        interviewSubmitting = false;
    }
}

async function loadInterviewReport() {
    const report = await requestJson(`/api/interview/sessions/${interviewSession.id}/report`);
    interviewSession.report = report;
}

function renderInterviewWorkspace() {
    if (!interviewOpen) return;
    elements.interviewSetup.hidden = Boolean(interviewSession);
    elements.interviewActive.hidden = !interviewSession;
    if (!interviewSession) return;

    const question = interviewSession.currentQuestion;
    const modeLabel = interviewSession.trainingMode === "DAILY_REVIEW" ? "到期复习" : "正式面试";
    elements.interviewProgress.textContent = `${modeLabel} · 第 ${interviewSession.answeredQuestions} / ${interviewSession.totalQuestions} 题`;
    elements.interviewProgressBar.style.width = `${interviewSession.progressPercent}%`;
    elements.interviewQuestionMeta.textContent = `${question?.category ?? "Java"} · ${question?.difficulty ?? ""}${question?.followUp ? " · 针对性追问" : ""}`;
    elements.interviewQuestionTitle.textContent = question?.title ?? "面试已结束";
    elements.interviewQuestionText.textContent = question?.questionText ?? "请查看下方总结报告。";
    const completed = interviewSession.status === "COMPLETED";
    if (completed) elements.interviewAnswerForm.hidden = true;
    elements.finishInterviewButton.hidden = completed && Boolean(interviewSession.report);
    elements.finishInterviewButton.textContent = completed ? "查看报告" : "结束并生成报告";
    if (interviewSession.report) renderInterviewReport(interviewSession.report);
}

function renderInterviewEvaluation(evaluation) {
    const current = interviewSession?.currentQuestion;
    const safeEvaluation = evaluation ?? {};
    const list = value => Array.isArray(value) ? value.filter(Boolean) : [];
    const renderList = (container, values, emptyText) => {
        container.replaceChildren();
        const items = list(values);
        if (items.length === 0) {
            const paragraph = document.createElement("p");
            paragraph.textContent = emptyText;
            container.append(paragraph);
            return;
        }
        items.forEach(value => {
            const paragraph = document.createElement("p");
            paragraph.textContent = value;
            container.append(paragraph);
        });
    };
    elements.interviewFeedback.hidden = false;
    elements.interviewScore.textContent = safeEvaluation.totalScore ?? 0;
    elements.interviewScoreGrid.replaceChildren();
    [["正确性", safeEvaluation.correctness], ["完整性", safeEvaluation.completeness], ["原理深度", safeEvaluation.principleDepth], ["面试表达", safeEvaluation.expression]]
        .forEach(([label, score]) => {
            const item = document.createElement("span");
            item.textContent = `${label} ${score}`;
            elements.interviewScoreGrid.append(item);
        });
    const scoreSource = { MODEL: "模型评分", RULE_BASED: "离线规则评分", FALLBACK: "降级估分（未计入学习记录）", LEGACY: "历史评分" };
    elements.scoreReason.textContent = (scoreSource[safeEvaluation.source] || "历史评分") + " · "
        + (safeEvaluation.scoreReason || "暂无评分依据，请重新提交后查看详细评价。");
    elements.coveredKnowledge.textContent = list(safeEvaluation.coveredKnowledgePoints).join("、") || "暂未覆盖明确知识点";
    elements.missingKnowledge.textContent = list(safeEvaluation.missingKnowledgePoints).join("、") || "没有明显缺失";
    renderList(elements.interviewShortcomings, safeEvaluation.shortcomings,
        "暂无具体不足记录。请结合评分依据检查回答中的原理、边界和场景。");
    elements.interviewRecommendedAnswer.textContent = safeEvaluation.recommendedAnswer || "暂无参考回答。";
    renderList(elements.interviewMisconceptions, safeEvaluation.misconceptions, "未识别到明显误解。");
    renderList(elements.interviewSuggestions, safeEvaluation.suggestions, "暂无额外改进建议。");
    const maxFollowUps = current?.maxFollowUps ?? 2;
    const usedFollowUps = current?.followUp ? (current.followUpCount ?? 0) : 0;
    const atFollowUpLimit = usedFollowUps >= maxFollowUps;
    if (interviewSession.status === "COMPLETED") {
        elements.followUpProgress.textContent = "";
        elements.followUpHint.textContent = "本场训练已完成，可以查看报告。";
    } else if (atFollowUpLimit) {
        elements.followUpProgress.textContent = "本题追问 " + usedFollowUps + " / " + maxFollowUps
            + "，已达到追问上限。";
        elements.followUpHint.textContent = "本题追问次数已达上限，将进入下一题。";
    } else if (safeEvaluation.needsFollowUp) {
        const nextFollowUp = Math.min(maxFollowUps, usedFollowUps + 1);
        elements.followUpProgress.textContent = "本题追问 " + usedFollowUps + " / " + maxFollowUps
            + "，下一步将进行第 " + nextFollowUp + " 次追问。";
        elements.followUpHint.textContent = "建议追问：" + (safeEvaluation.recommendedFollowUpQuestion
            || "请进一步说明原理、边界条件和实际场景。");
    } else {
        elements.followUpProgress.textContent = "";
        elements.followUpHint.textContent = "当前题目评价已完成，可以继续下一题。";
    }
    if (safeEvaluation.source === "FALLBACK") {
        elements.followUpProgress.textContent = "评分服务暂不可用";
        elements.followUpHint.textContent = "本次参考估分未计入学习记录，请重新提交当前答案。";
    }
}

function clearInterviewEvaluation() {
    elements.reviewScheduleHint.textContent = "";
    document.querySelector("#interviewAnswerStatus").hidden = true;
    elements.nextInterviewButton.hidden = true;
    elements.interviewFeedback.hidden = true;
    elements.interviewReport.hidden = true;
    elements.interviewAnswerInput.value = "";
    elements.interviewAnswerForm.hidden = false;
}

function renderInterviewReport(report) {
    elements.interviewReport.hidden = false;
    elements.reportTotalScore.textContent = report.totalScore;
    elements.reportDomainScores.textContent = Object.entries(report.domainScores)
        .map(([domain, score]) => `${domain}: ${score}`).join("  ·  ") || "暂无领域数据";
    elements.reportWeakPoints.textContent = report.weakKnowledgePoints.join("、") || "暂无明显薄弱点";
    elements.reportAdvice.textContent = report.nextTrainingAdvice;
    const turns = (report.turns ?? []).filter(turn => turn.status === "EVALUATED"
        && turn.evaluation && turn.evaluation.source !== "FALLBACK");
    document.querySelector("#reportTurnSection").hidden = turns.length === 0;
    const turnList = document.querySelector("#reportTurns");
    turnList.replaceChildren(...turns.map(turn => {
        const evaluation = turn.evaluation;
        const details = document.createElement("details");
        details.className = "feedback-section";
        const summary = document.createElement("summary");
        summary.textContent = `第 ${turn.sequenceNo} 轮 · ${turn.questionText || turn.questionTitle} · ${evaluation.totalScore} 分`;
        details.append(summary);
        const fields = [
            ["分项评分", `正确性 ${evaluation.correctness} · 完整性 ${evaluation.completeness} · 原理深度 ${evaluation.principleDepth} · 面试表达 ${evaluation.expression}`],
            ["你的回答", turn.userAnswer],
            ["评分依据", evaluation.scoreReason],
            ["已覆盖知识点", evaluation.coveredKnowledgePoints?.join("、")],
            ["缺失知识点", evaluation.missingKnowledgePoints?.join("、")],
            ["具体不足", evaluation.shortcomings?.join("\n")],
            ["误解", evaluation.misconceptions?.join("\n")],
            ["改进建议", evaluation.suggestions?.join("\n")],
            ["参考回答", evaluation.recommendedAnswer]
        ];
        for (const [label, value] of fields) {
            if (!value) continue;
            const heading = document.createElement("h4");
            heading.textContent = label;
            const content = document.createElement("p");
            content.className = "reference-answer";
            content.textContent = value;
            details.append(heading, content);
        }
        return details;
    }));
}

async function ensureConversation(firstMessage) {
    const existing = currentConversation();
    if (existing) {
        return existing;
    }

    const created = await requestJson("/api/conversations", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            mode: selectedMode,
            title: firstMessage.trim().slice(0, 22) || "新对话"
        })
    });
    const conversation = { ...created, messages: [] };
    conversations.unshift(conversation);
    activeConversationId = conversation.id;
    return conversation;
}

async function switchConversation(id) {
    if (isSending) {
        showToast("请等待当前回答完成");
        return;
    }

    const conversation = conversations.find(item => item.id === id);
    if (!conversation) {
        return;
    }

    try {
        await loadConversationMessages(conversation);
        activeConversationId = id;
        selectedMode = conversation.mode ?? DEFAULT_MODE;
        render();
        closeSidebar();
    } catch (error) {
        showToast("读取会话消息失败");
        console.error(error);
    }
}

async function deleteConversation(id) {
    if (isSending) {
        showToast("请等待当前回答完成");
        return;
    }

    try {
        await requestJson(`/api/conversations/${id}`, { method: "DELETE" });
        await AttachmentPreview.remove(id);
        renderPendingAttachment();
        conversations = conversations.filter(item => item.id !== id);
        if (activeConversationId === id) {
            activeConversationId = conversations[0]?.id ?? null;
            selectedMode = conversations[0]?.mode ?? DEFAULT_MODE;
            if (conversations[0]) {
                await loadConversationMessages(conversations[0]);
            }
        }
        render();
    } catch (error) {
        showToast("删除会话失败");
        console.error(error);
    }
}

async function clearHistory() {
    if (conversations.length === 0 || !window.confirm("确定清空全部聊天记录吗？此操作无法撤销。")) {
        return;
    }

    try {
        await requestJson("/api/conversations", { method: "DELETE" });
        await AttachmentPreview.remove();
        renderPendingAttachment();
        conversations = [];
        activeConversationId = null;
        selectedMode = DEFAULT_MODE;
        render();
    } catch (error) {
        showToast("清空聊天记录失败");
        console.error(error);
    }
}

function setMode(mode) {
    if (!MODE_META[mode] || isSending) {
        return;
    }

    if (currentConversation()?.messages?.length) {
        activeConversationId = null;
    }
    selectedMode = mode;
    render();
    elements.input.focus();
}

function render() {
    renderHistory();
    renderHeader();
    renderMessages();
}

function renderHistory() {
    elements.historyList.replaceChildren();
    if (conversations.length === 0) {
        renderHistoryGroup(elements.historyList, "general", []);
        renderHistoryGroup(elements.historyList, "interview", []);
        return;
    }

    const sortedConversations = conversations
        .slice()
        .sort((a, b) => new Date(b.updatedAt) - new Date(a.updatedAt));

    ["general", "interview"].forEach(mode => {
        renderHistoryGroup(
            elements.historyList,
            mode,
            sortedConversations.filter(conversation => (conversation.mode ?? DEFAULT_MODE) === mode)
        );
    });
}

function renderHistoryGroup(container, mode, groupConversations) {
    const group = document.createElement("section");
    group.className = "history-group";

    const groupId = `history-group-${mode}`;
    const toggle = document.createElement("button");
    toggle.type = "button";
    toggle.className = "history-group-toggle";
    toggle.setAttribute("aria-expanded", String(!collapsedHistoryGroups[mode]));
    toggle.setAttribute("aria-controls", groupId);
    toggle.addEventListener("click", () => toggleHistoryGroup(mode));

    const chevron = document.createElement("span");
    chevron.className = "history-group-chevron";
    chevron.textContent = "⌄";
    chevron.setAttribute("aria-hidden", "true");
    const label = document.createElement("span");
    label.className = "history-group-label";
    label.textContent = MODE_META[mode].label;
    const count = document.createElement("span");
    count.className = "history-group-count";
    count.textContent = String(groupConversations.length);
    toggle.append(chevron, label, count);

    const list = document.createElement("div");
    list.className = "history-group-list";
    list.id = groupId;
    list.hidden = Boolean(collapsedHistoryGroups[mode]);

    if (groupConversations.length === 0) {
        const empty = document.createElement("div");
        empty.className = "history-group-empty";
        empty.textContent = "还没有聊天记录";
        list.append(empty);
    } else {
        groupConversations.forEach(conversation => list.append(createHistoryItem(conversation)));
    }

    group.append(toggle, list);
    container.append(group);
}

function createHistoryItem(conversation) {
    const item = document.createElement("div");
    item.className = `history-item${conversation.id === activeConversationId ? " active" : ""}`;

    const openButton = document.createElement("button");
    openButton.type = "button";
    openButton.className = "history-open";
    openButton.addEventListener("click", () => switchConversation(conversation.id));

    const content = document.createElement("span");
    content.className = "history-item-content";
    const title = document.createElement("strong");
    title.textContent = conversation.title || "新对话";
    const meta = document.createElement("span");
    meta.textContent = `${MODE_META[conversation.mode]?.label ?? "Java 面试"} · ${formatTime(conversation.updatedAt)}`;
    content.append(title, meta);
    openButton.append(content);

    const deleteButton = document.createElement("button");
    deleteButton.type = "button";
    deleteButton.className = "history-delete";
    deleteButton.title = "删除该对话";
    deleteButton.setAttribute("aria-label", `删除 ${conversation.title}`);
    deleteButton.textContent = "×";
    deleteButton.addEventListener("click", event => {
        event.stopPropagation();
        deleteConversation(conversation.id);
    });

    item.append(openButton, deleteButton);
    return item;
}

function loadCollapsedHistoryGroups() {
    try {
        const saved = JSON.parse(localStorage.getItem(HISTORY_GROUPS_KEY) ?? "{}");
        return {
            general: Boolean(saved.general),
            interview: Boolean(saved.interview)
        };
    } catch {
        return { general: false, interview: false };
    }
}

function toggleHistoryGroup(mode) {
    collapsedHistoryGroups[mode] = !collapsedHistoryGroups[mode];
    try {
        localStorage.setItem(HISTORY_GROUPS_KEY, JSON.stringify(collapsedHistoryGroups));
    } catch {
        // localStorage 不可用时不影响当前页面的折叠操作。
    }
    renderHistory();
}

function renderHeader() {
    const conversation = currentConversation();
    const mode = conversation?.mode ?? selectedMode;
    elements.conversationTitle.textContent = conversation?.title ?? "新对话";
    elements.conversationSubtitle.textContent = MODE_META[mode].subtitle;
    elements.input.placeholder = MODE_META[mode].placeholder;
    elements.modeButtons.forEach(button => {
        const active = button.dataset.mode === mode;
        button.classList.toggle("active", active);
        button.setAttribute("aria-pressed", String(active));
    });
}

function renderEmptyState() {
    const mode = selectedMode;
    const heading = elements.emptyState.querySelector("h1");
    const description = elements.emptyState.querySelector("p");
    const suggestions = [...elements.suggestions.querySelectorAll("button")];

    if (mode === "general") {
        heading.textContent = "嗨，我是你的桌面小助手";
        description.textContent = "可以聊聊学习计划、代码思路，或者任何你正在琢磨的事情。";
        ["帮我制定今天的 Java 学习计划", "解释一下什么是依赖注入", "给我一道简单的 Java 热身题"]
            .forEach((text, index) => suggestions[index].textContent = text);
    } else {
        heading.textContent = "今天想复习哪道 Java 面试题？";
        description.textContent = "我会先检索你的本地题库，再整理成适合面试表达的答案。";
        ["HashMap 的底层结构是什么？", "说说 synchronized 的实现原理", "JVM 垃圾回收算法有哪些？"]
            .forEach((text, index) => suggestions[index].textContent = text);
    }
}

function renderMessages() {
    const conversation = currentConversation();
    const messages = conversation?.messages ?? [];
    elements.emptyState.classList.toggle("hidden", messages.length > 0);
    elements.messages.classList.toggle("visible", messages.length > 0);
    renderEmptyState();

    const nodes = messages.map(message => {
        const signature = JSON.stringify(message);
        let view = messageViews.get(message);
        if (!view || view.signature !== signature) {
            view = { node: createMessageElement(message), signature };
            messageViews.set(message, view);
        }
        return view.node;
    });
    // Preserve untouched history nodes, selections and open <details> elements.
    Array.from(elements.messages.children).forEach(node => {
        if (nodes.indexOf(node) < 0) node.remove();
    });
    nodes.forEach((node, index) => {
        if (elements.messages.children[index] !== node) {
            elements.messages.insertBefore(node, elements.messages.children[index] || null);
        }
    });
    retainAttachmentUrls();
    requestAnimationFrame(scrollToBottom);
}

function createMessageElement(message) {
    const row = document.createElement("article");
    row.className = `message ${message.role}`;

    if (message.role === "assistant") {
        const avatar = document.createElement("div");
        avatar.className = "avatar";
        const image = document.createElement("img");
        image.src = "/assets/pet.gif";
        image.alt = "my-agent";
        avatar.append(image);
        row.append(avatar);
    }

    const body = document.createElement("div");
    body.className = "message-body";
    const label = document.createElement("span");
    label.className = "message-label";
    label.textContent = message.role === "user" ? "你" : "my-agent";
    if (message.role === "assistant") {
        const answerContent = document.createElement("div");
        answerContent.className = "answer-content markdown-body";
        if (message.pending && !message.content) {
            answerContent.append(createTypingIndicator());
        } else {
            if (message.streaming) {
                answerContent.textContent = message.content || "";
                answerContent.style.whiteSpace = "pre-wrap";
            } else {
                answerContent.innerHTML = renderMarkdown(message.content || "");
            }
            if (message.streaming) {
                const cursor = document.createElement("span");
                cursor.className = "streaming-cursor";
                cursor.setAttribute("aria-hidden", "true");
                answerContent.append(cursor);
            }
        }
        body.append(label, answerContent);
    } else {
        const attachmentParts = AttachmentPreview.messageParts(message);
        body.append(label);
        if (attachmentParts.item) body.append(AttachmentPreview.card(attachmentParts.item));
        const bubble = document.createElement("div");
        bubble.className = "bubble";
        bubble.textContent = attachmentParts.text;
        if (attachmentParts.text.length > 150) {
            const collapse = document.createElement("details");
            collapse.className = "user-message-collapse";
            const summary = document.createElement("summary");
            summary.textContent = `查看完整问题（${attachmentParts.text.length} 个字符）`;
            collapse.append(summary, bubble);
            body.append(collapse);
        } else if (attachmentParts.text) {
            body.append(bubble);
        }
    }

    if (message.role === "assistant" && Array.isArray(message.progress)
        && message.progress.length > 0) {
        body.append(createProgressPanel(message));
    }

    if (Array.isArray(message.references) && message.references.length > 0) {
        const references = document.createElement("div");
        references.className = "references";
        const heading = document.createElement("strong");
        heading.textContent = "本地题库参考";
        references.append(heading);
        message.references.forEach(reference => {
            const line = document.createElement("div");
            line.append(document.createTextNode(`#${reference.id} ${reference.title}`));
            if (reference.aiGenerated) {
                const badge = document.createElement("span");
                badge.className = "reference-ai-badge";
                badge.textContent = "AI 生成";
                line.append(badge);
            }
            references.append(line);
        });
        body.append(references);
    }

    const aiGenerated = message.role === "assistant"
        && (Boolean(message.aiGenerated) || (!message.pending && (!message.references || message.references.length === 0)));
    if (aiGenerated && !message.pending) {
        const notice = document.createElement("div");
        notice.className = "ai-notice";
        notice.textContent = "内容由大模型生成，注意辨别";
        body.append(notice);
    }

    if (message.role === "assistant" && !message.pending && message.runId && !message.error) {
        const feedback = document.createElement("div");
        feedback.className = "message-feedback";
        const prompt = document.createElement("span");
        prompt.textContent = message.feedback == null ? "这条回答对你有帮助吗？" : "已记录反馈";
        feedback.append(prompt);

        if (message.feedback == null) {
            feedback.append(
                createFeedbackButton(message, true, "有帮助"),
                createFeedbackButton(message, false, "没帮助")
            );
        } else {
            const result = document.createElement("span");
            result.className = "feedback-result";
            result.textContent = message.feedback ? "有帮助" : "没帮助";
            feedback.append(result);
        }
        body.append(feedback);
    }

    const timeValue = message.sentAt || message.occurredAt || message.createdAt;
    if (timeValue) {
        const time = document.createElement("div");
        time.className = "message-time";
        time.textContent = formatTime(timeValue);
        body.append(time);
    }

    row.append(body);
    return row;
}

function createProgressPanel(message) {
    const panel = document.createElement("div");
    panel.className = "response-progress";
    const heading = document.createElement("div");
    heading.className = "response-progress-heading";
    heading.textContent = message.pending || message.streaming ? "处理进度" : "处理完成";
    panel.append(heading);

    const list = document.createElement("div");
    list.className = "response-progress-list";
    message.progress.forEach(item => {
        const row = document.createElement("div");
        row.className = `response-progress-item ${item.status || "done"}`;
        const marker = document.createElement("span");
        marker.className = "response-progress-marker";
        marker.textContent = item.status === "active" ? "·" : "✓";
        marker.setAttribute("aria-hidden", "true");
        const text = document.createElement("span");
        text.textContent = item.message;
        row.append(marker, text);
        list.append(row);
    });
    panel.append(list);
    return panel;
}

function createFeedbackButton(message, helpful, text) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "feedback-button";
    button.textContent = text;
    button.disabled = Boolean(message.feedbackPending);
    button.addEventListener("click", () => submitFeedback(message, helpful));
    return button;
}

async function submitFeedback(message, helpful) {
    if (!message.runId || message.feedbackPending || message.feedback != null) {
        return;
    }

    message.feedbackPending = true;
    renderMessages();
    try {
        await requestJson(`/api/agent/runs/${encodeURIComponent(message.runId)}/feedback`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ helpful })
        });
        message.feedback = helpful;
        showToast("反馈已记录");
    } catch (error) {
        showToast(error.message || "反馈提交失败");
    } finally {
        message.feedbackPending = false;
        renderMessages();
    }
}

async function sendMessage(rawMessage) {
    const message = rawMessage.trim();
    const attachment = pendingAttachment;
    if ((!message && !attachment) || isSending) {
        return;
    }

    isSending = true;
    elements.input.value = "";
    resizeTextarea();
    elements.sendButton.disabled = true;
    elements.attachmentButton.disabled = true;
    elements.attachmentRemove.disabled = true;

    let conversation = null;
    let pendingMessage = null;
    try {
        const userContent = attachment
            ? `[附件：${attachment.name}]${message ? `\n${message}` : ""}`
            : message;
        conversation = await ensureConversation(message || attachment.name);
        conversation.messages.push({ id: createId(), role: "user", content: userContent,
            attachment: attachment ? { name: attachment.name, file: attachment } : null,
            sentAt: new Date().toISOString() });
        pendingMessage = {
            id: createId(),
            role: "assistant",
            content: "",
            pending: true,
            sentAt: new Date().toISOString(),
            progress: [{ stage: "starting", message: attachment ? "正在准备识别附件" : "正在连接回答服务", status: "active" }]
        };
        conversation.messages.push(pendingMessage);
        render();

        let body;
        if (attachment) {
            body = await streamAttachment(conversation.id, attachment, message, pendingMessage);
        } else {
            body = await streamConversation(conversation.id, message, pendingMessage);
        }

        pendingMessage.pending = false;
        pendingMessage.streaming = false;
        pendingMessage.content = pendingMessage.content || body.answer || "模型没有返回有效内容，请稍后再试。";
        pendingMessage.references = Array.isArray(body.references) ? body.references : [];
        pendingMessage.aiGenerated = Boolean(body.aiGenerated);

        if (attachment && body.runId) {
            try {
                await AttachmentPreview.save(conversation.id, body.runId, attachment, body.extractedTextPreview);
            } catch {
                showToast("附件已分析，但浏览器未能保存原文件；刷新后可能无法预览");
            }
        }
        await loadConversationMessages(conversation);
        const savedAssistant = [...conversation.messages]
            .reverse()
            .find(item => item.role === "assistant");
        if (savedAssistant && body.runId) {
            savedAssistant.runId = body.runId;
        }
        if (attachment) {
            clearPendingAttachment();
        }
    } catch (error) {
        if (attachment) {
            elements.input.value = message;
            resizeTextarea();
        }
        if (pendingMessage) {
            pendingMessage.pending = false;
            pendingMessage.content = error.message || "请求失败，请检查后端服务。";
            pendingMessage.streaming = false;
            pendingMessage.error = true;
        }
        showToast(error.message || "请求失败");
        console.error(error);
    } finally {
        isSending = false;
        elements.sendButton.disabled = false;
        elements.attachmentButton.disabled = false;
        elements.attachmentRemove.disabled = false;
        render();
        elements.input.focus();
    }
}

function streamConversation(conversationId, message, pendingMessage) {
    return streamSseRequest(
        `/api/conversations/${encodeURIComponent(conversationId)}/chat/stream`,
        JSON.stringify({ message }),
        "application/json",
        pendingMessage
    );
}

function streamAttachment(conversationId, file, instruction, pendingMessage) {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("instruction", instruction || "");
    formData.append("conversationId", conversationId);
    return streamSseRequest(
        "/api/attachments/analyze/stream",
        formData,
        null,
        pendingMessage
    );
}

function streamSseRequest(url, requestBody, requestContentType, pendingMessage) {
    return new Promise((resolve, reject) => {
        const xhr = new XMLHttpRequest();
        let sseBuffer = "";
        let consumedLength = 0;
        let donePayload = null;
        let streamError = null;
        let frame = null;
        activeStreamRequest = xhr;
        const refresh = () => {
            if (frame !== null) return;
            frame = window.requestAnimationFrame(() => {
                frame = null;
                const previous = messageViews.get(pendingMessage);
                if (!previous || !elements.messages.contains(previous.node)) return;
                const node = createMessageElement(pendingMessage);
                previous.node.parentNode.replaceChild(node, previous.node);
                messageViews.set(pendingMessage, { node, signature: JSON.stringify(pendingMessage) });
                scrollToBottom();
            });
        };
        const cleanup = () => {
            if (frame !== null) window.cancelAnimationFrame(frame);
            frame = null;
            if (activeStreamRequest === xhr) activeStreamRequest = null;
        };

        const consumeResponse = () => {
            const nextText = xhr.responseText.slice(consumedLength);
            consumedLength = xhr.responseText.length;
            if (nextText) {
                sseBuffer += nextText;
                consumeSseBuffer(false);
            }
        };

        const consumeSseBuffer = flush => {
            let separator;
            while ((separator = sseBuffer.search(/\r?\n\r?\n/)) >= 0) {
                const block = sseBuffer.slice(0, separator);
                const separatorText = sseBuffer.slice(separator).match(/^\r?\n\r?\n/)[0];
                sseBuffer = sseBuffer.slice(separator + separatorText.length);
                dispatchSseBlock(block);
            }
            if (flush && sseBuffer.trim()) {
                dispatchSseBlock(sseBuffer);
                sseBuffer = "";
            }
        };

        const dispatchSseBlock = block => {
            let eventName = "message";
            const dataLines = [];
            block.split(/\r?\n/).forEach(line => {
                if (line.startsWith("event:")) {
                    eventName = line.slice(6).trim();
                } else if (line.startsWith("data:")) {
                    dataLines.push(line.slice(5).trimStart());
                }
            });
            if (dataLines.length === 0) return;

            let payload;
            try {
                payload = JSON.parse(dataLines.join("\n"));
            } catch (error) {
                streamError = new Error("流式回答格式无法解析");
                return;
            }

            if (eventName === "phase") {
                appendProgress(pendingMessage, payload.stage, payload.message);
                refresh();
            } else if (eventName === "answer") {
                pendingMessage.pending = false;
                pendingMessage.streaming = true;
                pendingMessage.content += payload.content || "";
                refresh();
            } else if (eventName === "done") {
                donePayload = payload;
                markProgressCompleted(pendingMessage);
            } else if (eventName === "error") {
                streamError = new Error(payload.message || "回答生成失败");
            }
        };

        xhr.onprogress = consumeResponse;
        xhr.onload = () => {
            cleanup();
            if (xhr.status < 200 || xhr.status >= 300) {
                reject(new Error(readXhrError(xhr)));
                return;
            }
            consumeResponse();
            consumeSseBuffer(true);
            cleanup();
            if (streamError) {
                reject(streamError);
                return;
            }
            if (!donePayload) {
                reject(new Error("流式回答未正常结束"));
                return;
            }
            pendingMessage.pending = false;
            pendingMessage.streaming = false;
            cleanup();
            renderMessages();
            resolve(donePayload);
        };
        xhr.onerror = () => { cleanup(); reject(new Error("无法连接回答服务")); };
        xhr.onabort = () => { cleanup(); reject(new Error("回答请求已取消")); };
        xhr.ontimeout = () => { cleanup(); reject(new Error("回答服务超时，请稍后重试")); };
        xhr.open("POST", url, true);
        xhr.timeout = 125000;
        if (requestContentType) {
            xhr.setRequestHeader("Content-Type", requestContentType);
        }
        xhr.setRequestHeader("Accept", "text/event-stream");
        xhr.send(requestBody);
    });
}

function appendProgress(message, stage, text) {
    if (!Array.isArray(message.progress)) {
        message.progress = [];
    }
    message.progress.forEach(item => item.status = "done");
    message.progress.push({ stage: stage || "processing", message: text || "正在处理", status: "active" });
}

function markProgressCompleted(message) {
    if (!Array.isArray(message.progress)) return;
    message.progress.forEach(item => item.status = "done");
}

function readXhrError(xhr) {
    try {
        const body = JSON.parse(xhr.responseText || "{}");
        return body.detail || body.message || `请求失败（${xhr.status}）`;
    } catch {
        return `请求失败（${xhr.status}）`;
    }
}

function selectAttachment(file) {
    if (!file) {
        return;
    }
    const extension = file.name.includes(".") ? file.name.split(".").pop().toLowerCase() : "";
    const supported = new Set(["png", "jpg", "jpeg", "webp", "txt", "md", "pdf", "docx"]);
    if (!supported.has(extension)) {
        showToast("仅支持 PNG、JPG、WebP、TXT、MD、PDF 和 DOCX 文件");
        elements.attachmentInput.value = "";
        return;
    }
    if (file.size > 10 * 1024 * 1024) {
        showToast("文件不能超过 10 MB");
        elements.attachmentInput.value = "";
        return;
    }
    pendingAttachment = file;
    AttachmentPreview.close(false);
    renderPendingAttachment();
    elements.input.focus();
}

function renderPendingAttachment() {
    elements.attachmentName.replaceChildren();
    elements.attachmentSelection.hidden = !pendingAttachment;
    if (pendingAttachment) {
        elements.attachmentName.append(AttachmentPreview.card(
            { name: pendingAttachment.name, file: pendingAttachment }, true));
    }
    retainAttachmentUrls();
}

function retainAttachmentUrls() {
    AttachmentPreview.retain([pendingAttachment,
        ...(currentConversation()?.messages || []).map(message => message.attachment?.file)]);
}

function clearPendingAttachment() {
    AttachmentPreview.close(false);
    pendingAttachment = null;
    elements.attachmentInput.value = "";
    renderPendingAttachment();
}

function createId() {
    return crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

function resizeTextarea() {
    elements.input.style.height = "auto";
    elements.input.style.height = `${Math.min(elements.input.scrollHeight, 150)}px`;
}

function scrollToBottom() {
    elements.messageArea.scrollTop = elements.messageArea.scrollHeight;
}

function formatTime(timestamp) {
    const date = new Date(timestamp);
    const today = new Date();
    if (date.toDateString() === today.toDateString()) {
        return date.toLocaleTimeString("zh-CN", { hour: "2-digit", minute: "2-digit" });
    }
    return date.toLocaleDateString("zh-CN", { month: "2-digit", day: "2-digit" });
}

function openSidebar() {
    elements.sidebar.classList.add("open");
    elements.sidebarBackdrop.classList.add("visible");
}

function closeSidebar() {
    elements.sidebar.classList.remove("open");
    elements.sidebarBackdrop.classList.remove("visible");
}

function showToast(message) {
    window.clearTimeout(toastTimer);
    elements.toast.textContent = message;
    elements.toast.classList.add("visible");
    toastTimer = window.setTimeout(() => elements.toast.classList.remove("visible"), 3200);
}

function createTypingIndicator() {
    const typing = document.createElement("span");
    typing.className = "typing";
    typing.setAttribute("aria-label", "正在思考");
    typing.append(document.createElement("span"), document.createElement("span"), document.createElement("span"));
    return typing;
}

function escapeHtml(value) {
    return value
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

function renderMarkdown(markdown) {
    const source = String(markdown).replace(/\r\n?/g, "\n");
    const lines = source.split("\n");
    const output = [];
    let paragraph = [];
    let listType = null;
    let listItems = [];
    let codeLines = null;

    const flushParagraph = () => {
        if (paragraph.length === 0) {
            return;
        }
        output.push(`<p>${renderInlineMarkdown(paragraph.join("\n")).replaceAll("\n", "<br>")}</p>`);
        paragraph = [];
    };
    const flushList = () => {
        if (!listType) {
            return;
        }
        output.push(`<${listType}>${listItems.map(item => `<li>${renderInlineMarkdown(item)}</li>`).join("")}</${listType}>`);
        listType = null;
        listItems = [];
    };

    for (let index = 0; index < lines.length; index += 1) {
        const line = lines[index];

        if (codeLines) {
            if (/^\s*```/.test(line)) {
                output.push(`<pre><code>${escapeHtml(codeLines.join("\n"))}</code></pre>`);
                codeLines = null;
            } else {
                codeLines.push(line);
            }
            continue;
        }

        const fence = line.match(/^\s*```(?:[\w+#.-]+)?\s*$/);
        if (fence) {
            flushParagraph();
            flushList();
            codeLines = [];
            continue;
        }

        const table = parseTableAt(lines, index);
        if (table) {
            flushParagraph();
            flushList();
            output.push(table.html);
            index = table.nextIndex - 1;
            continue;
        }

        if (/^\s*$/.test(line)) {
            flushParagraph();
            flushList();
            continue;
        }

        const heading = line.match(/^\s*(#{1,4})\s+(.+?)\s*#*\s*$/);
        if (heading) {
            flushParagraph();
            flushList();
            const level = heading[1].length;
            output.push(`<h${level}>${renderHeading(heading[2])}</h${level}>`);
            continue;
        }

        if (/^\s*(?:---+|\*\*\*+)\s*$/.test(line)) {
            flushParagraph();
            flushList();
            output.push("<hr>");
            continue;
        }

        const quote = line.match(/^\s*>\s?(.*)$/);
        if (quote) {
            flushParagraph();
            flushList();
            output.push(`<blockquote>${renderInlineMarkdown(quote[1])}</blockquote>`);
            continue;
        }

        const list = line.match(/^\s*([-*+] |\d+[.)] )(.+)$/);
        if (list) {
            flushParagraph();
            const nextListType = /^\d/.test(list[1]) ? "ol" : "ul";
            if (listType && listType !== nextListType) {
                flushList();
            }
            listType = nextListType;
            listItems.push(list[2]);
            continue;
        }

        flushList();
        paragraph.push(line);
    }

    if (codeLines) {
        output.push(`<pre><code>${escapeHtml(codeLines.join("\n"))}</code></pre>`);
    }
    flushParagraph();
    flushList();
    return output.join("");
}

function parseTableAt(lines, startIndex) {
    if (startIndex + 1 >= lines.length) {
        return null;
    }

    const headers = splitTableCells(lines[startIndex]);
    const separator = splitTableCells(lines[startIndex + 1]);
    if (headers.length < 2 || separator.length < 2
        || !separator.every(cell => /^:?-{3,}:?$/.test(cell))) {
        return null;
    }

    const alignments = headers.map((_, column) => {
        const marker = separator[column] ?? "---";
        if (marker.startsWith(":") && marker.endsWith(":")) {
            return "center";
        }
        if (marker.endsWith(":")) {
            return "right";
        }
        return "left";
    });

    const rows = [];
    let nextIndex = startIndex + 2;
    while (nextIndex < lines.length && !/^\s*$/.test(lines[nextIndex])) {
        const cells = splitTableCells(lines[nextIndex]);
        if (cells.length < 2) {
            break;
        }
        rows.push(headers.map((_, column) => cells[column] ?? ""));
        nextIndex += 1;
    }

    const headerHtml = headers.map((cell, column) =>
        `<th class="align-${alignments[column]}">${renderInlineMarkdown(cell)}</th>`
    ).join("");
    const bodyHtml = rows.map(row =>
        `<tr>${row.map((cell, column) =>
            `<td class="align-${alignments[column]}">${renderInlineMarkdown(cell)}</td>`
        ).join("")}</tr>`
    ).join("");

    return {
        html: `<div class="table-wrap"><table><thead><tr>${headerHtml}</tr></thead>`
            + `<tbody>${bodyHtml}</tbody></table></div>`,
        nextIndex
    };
}

function splitTableCells(line) {
    let source = String(line).trim();
    if (source.startsWith("|")) {
        source = source.slice(1);
    }
    if (source.endsWith("|") && !source.endsWith("\\|")) {
        source = source.slice(0, -1);
    }

    const cells = [];
    let cell = "";
    for (let index = 0; index < source.length; index += 1) {
        const character = source[index];
        if (character === "\\" && source[index + 1] === "|") {
            cell += "|";
            index += 1;
        } else if (character === "|") {
            cells.push(cell.trim());
            cell = "";
        } else {
            cell += character;
        }
    }
    cells.push(cell.trim());
    return cells;
}

function renderHeading(value) {
    const marker = String(value).match(/^\s*(🔹|💡|⚠️|⚠|✅|📌|🔍|🌟)\s*/);
    if (!marker) {
        return renderInlineMarkdown(value);
    }

    const title = String(value).slice(marker[0].length);
    return `<span class="heading-marker" aria-hidden="true">${renderEmojiFallback(escapeHtml(marker[1]))}</span>`
        + `<span class="heading-title">${renderInlineMarkdown(title)}</span>`;
}

function renderInlineMarkdown(value) {
    const tokens = [];
    const protect = html => {
        const token = `\u0000${tokens.length}\u0000`;
        tokens.push(html);
        return token;
    };

    // Models sometimes emit HTML line breaks inside otherwise Markdown text.
    // Keep the tag as a controlled element instead of displaying `<br>`.
    const normalizedValue = String(value).replace(/<br\s*\/?>/gi, () => protect("<br>"));
    let result = escapeHtml(normalizedValue);
    result = result.replace(/`([^`\n]+)`/g, (_, code) => protect(`<code>${code}</code>`));
    result = result.replace(/!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)/g,
        (_, alt, url) => protect(`<img src="${safeUrl(url)}" alt="${alt}">`));
    result = result.replace(/\[([^\]]+)\]\(([^)\s]+)(?:\s+"[^"]*")?\)/g,
        (_, label, url) => protect(`<a href="${safeUrl(url)}" target="_blank" rel="noreferrer noopener">${label}</a>`));
    result = result.replace(/\*\*([^*\n]+)\*\*/g, "<strong>$1</strong>");
    result = result.replace(/__([^_\n]+)__/g, "<strong>$1</strong>");
    result = result.replace(/\*([^*\n]+)\*/g, "<em>$1</em>");
    result = result.replace(/_([^_\n]+)_/g, "<em>$1</em>");
    result = result.replace(/~~([^~\n]+)~~/g, "<del>$1</del>");
    result = renderEmojiFallback(result);

    return result.replace(/\u0000(\d+)\u0000/g, (_, index) => tokens[Number(index)]);
}

function renderEmojiFallback(value) {
    const replaced = EMOJI_FALLBACKS.reduce((result, item) => {
        const escapedEmoji = escapeHtml(item.emoji);
        const icon = `<span class="emoji-fallback emoji-${item.className}" role="img" aria-label="${item.label}">${item.symbol}</span>`;
        return result.split(escapedEmoji).join(icon);
    }, value);
    // Keep unknown pictographs readable on JavaFX WebView and systems without
    // color Emoji fonts. The neutral diamond is intentionally plain text.
    return replaced.replace(/[\u{2300}-\u{23FF}\u{2600}-\u{27BF}\u{1F000}-\u{1FAFF}](?:\uFE0E|\uFE0F)?/gu,
        '<span class="emoji-fallback emoji-generic" role="img" aria-label="图标">◆</span>');
}

function safeUrl(url) {
    const normalized = String(url).replaceAll("&amp;", "&").trim();
    return /^(https?:|mailto:)/i.test(normalized) ? escapeHtml(normalized) : "#";
}

function loadSidebarWidth() {
    try {
        const saved = localStorage.getItem(SIDEBAR_WIDTH_KEY);
        if (saved === null) {
            return null;
        }
        const width = Number(saved);
        if (Number.isFinite(width)) {
            return clampSidebarWidth(width);
        }
    } catch {
        // 使用 CSS 默认宽度。
    }
    return null;
}

function clampSidebarWidth(width) {
    const requestedWidth = Number.isFinite(width) ? width : 292;
    const viewportLimit = Math.max(SIDEBAR_MIN_WIDTH, Math.floor(window.innerWidth * 0.45));
    return Math.round(Math.max(SIDEBAR_MIN_WIDTH, Math.min(SIDEBAR_MAX_WIDTH, viewportLimit, requestedWidth)));
}

function setSidebarWidth(width, persist = true) {
    if (window.innerWidth <= 780) {
        return;
    }
    const nextWidth = clampSidebarWidth(width);
    document.documentElement.style.setProperty("--sidebar-width", `${nextWidth}px`);
    elements.sidebarResizer.setAttribute("aria-valuemin", String(SIDEBAR_MIN_WIDTH));
    elements.sidebarResizer.setAttribute("aria-valuemax", String(Math.min(SIDEBAR_MAX_WIDTH, Math.floor(window.innerWidth * 0.45))));
    elements.sidebarResizer.setAttribute("aria-valuenow", String(nextWidth));
    if (persist) {
        try {
            localStorage.setItem(SIDEBAR_WIDTH_KEY, String(nextWidth));
        } catch {
            // localStorage 不可用时仍保留当前页面宽度。
        }
    }
}

function startSidebarResize(event) {
    if (window.innerWidth <= 780 || event.button !== 0) {
        return;
    }
    event.preventDefault();
    sidebarResizeState = {
        startX: event.clientX,
        startWidth: elements.sidebar.getBoundingClientRect().width
    };
    document.body.classList.add("is-resizing");
    elements.sidebarResizer.setPointerCapture?.(event.pointerId);
}

function moveSidebarResize(event) {
    if (!sidebarResizeState) {
        return;
    }
    setSidebarWidth(sidebarResizeState.startWidth + event.clientX - sidebarResizeState.startX, false);
}

function finishSidebarResize() {
    if (!sidebarResizeState) {
        return;
    }
    sidebarResizeState = null;
    document.body.classList.remove("is-resizing");
    const width = parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--sidebar-width"));
    if (Number.isFinite(width)) {
        setSidebarWidth(width);
    }
}

function adjustSidebarWidth(delta) {
    const width = elements.sidebar.getBoundingClientRect().width;
    setSidebarWidth(width + delta);
}

elements.form.addEventListener("submit", event => {
    event.preventDefault();
    sendMessage(elements.input.value);
});

elements.attachmentButton.addEventListener("click", () => elements.attachmentInput.click());
elements.attachmentInput.addEventListener("change", () => selectAttachment(elements.attachmentInput.files?.[0]));
elements.attachmentRemove.addEventListener("click", clearPendingAttachment);

elements.startInterviewButton.addEventListener("click", () => openInterviewWorkspace());
elements.openReviewButton.addEventListener("click", () => openInterviewWorkspace("DAILY_REVIEW"));
elements.reviewForm.addEventListener("submit", createReview);
elements.interviewForm.addEventListener("submit", createInterview);
elements.interviewAnswerForm.addEventListener("submit", submitInterviewAnswer);
elements.nextInterviewButton.addEventListener("click", nextInterviewQuestion);
elements.finishInterviewButton.addEventListener("click", finishInterview);

elements.input.addEventListener("input", resizeTextarea);
elements.input.addEventListener("keydown", event => {
    const isEnter = event.key === "Enter" || event.keyCode === 13 || event.which === 13;
    if (isEnter && !event.shiftKey && !event.isComposing) {
        event.preventDefault();
        if (typeof elements.form.requestSubmit === "function") {
            elements.form.requestSubmit();
        } else {
            elements.form.dispatchEvent(new Event("submit", { cancelable: true }));
        }
    }
});

elements.modeButtons.forEach(button => button.addEventListener("click", () => setMode(button.dataset.mode)));
elements.suggestions.addEventListener("click", event => {
    const button = event.target.closest("button");
    if (button) {
        sendMessage(button.textContent);
    }
});
elements.petButton.addEventListener("click", () => {
    const greeting = selectedMode === "interview"
        ? "我已经准备好题库啦，挑一道题开始吧。"
        : "我在呢。今天想聊点什么？";
    showToast(greeting);
});
elements.newChatButton.addEventListener("click", startNewConversation);
elements.clearHistoryButton.addEventListener("click", clearHistory);
elements.menuButton.addEventListener("click", openSidebar);
elements.sidebarClose.addEventListener("click", closeSidebar);
elements.sidebarBackdrop.addEventListener("click", closeSidebar);
elements.sidebarResizer.addEventListener("pointerdown", startSidebarResize);
window.addEventListener("pointermove", moveSidebarResize);
window.addEventListener("pointerup", finishSidebarResize);
window.addEventListener("pointercancel", finishSidebarResize);
elements.sidebarResizer.addEventListener("keydown", event => {
    if (event.key === "ArrowLeft") {
        event.preventDefault();
        adjustSidebarWidth(-16);
    } else if (event.key === "ArrowRight") {
        event.preventDefault();
        adjustSidebarWidth(16);
    } else if (event.key === "Home") {
        event.preventDefault();
        setSidebarWidth(SIDEBAR_MIN_WIDTH);
    } else if (event.key === "End") {
        event.preventDefault();
        setSidebarWidth(SIDEBAR_MAX_WIDTH);
    }
});
window.addEventListener("resize", () => {
    if (window.innerWidth > 780) {
        const currentWidth = parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--sidebar-width"));
        setSidebarWidth(Number.isFinite(currentWidth) ? currentWidth : SIDEBAR_MIN_WIDTH);
    }
});

const savedSidebarWidth = loadSidebarWidth();
setSidebarWidth(savedSidebarWidth ?? 292, false);

render();
initialize();


// Health is explicit: lexical readiness and vector readiness are different states.
async function loadKnowledgeStatus() {
    const label = document.querySelector("#knowledgeStatus");
    const dot = document.querySelector("#knowledgeStatusDot");
    if (!label || !dot) return;
    try {
        const status = await requestJson("/api/rag/status");
        label.textContent = status.lexicalReady
            ? (status.vectorReady ? "知识库已连接" : "知识库可用 · 检索降级") : "知识库暂不可用";
        dot.classList.toggle("degraded", !status.vectorReady);
    } catch (error) {
        label.textContent = "知识库状态暂不可用";
        dot.classList.add("degraded");
    }
}
loadKnowledgeStatus();
