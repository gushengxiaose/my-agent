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
}

function currentConversation() {
    return conversations.find(item => item.id === activeConversationId) ?? null;
}

function startNewConversation() {
    activeConversationId = null;
    selectedMode = DEFAULT_MODE;
    render();
    closeSidebar();
    elements.input.focus();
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
    elements.messages.replaceChildren();
    elements.emptyState.classList.toggle("hidden", messages.length > 0);
    elements.messages.classList.toggle("visible", messages.length > 0);
    renderEmptyState();

    messages.forEach(message => elements.messages.append(createMessageElement(message)));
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
        if (message.pending) {
            answerContent.append(createTypingIndicator());
        } else {
            answerContent.innerHTML = renderMarkdown(message.content || "");
        }
        body.append(label, answerContent);
    } else {
        const bubble = document.createElement("div");
        bubble.className = "bubble";
        bubble.textContent = message.content;
        if (String(message.content || "").length > 150) {
            const collapse = document.createElement("details");
            collapse.className = "user-message-collapse";
            const summary = document.createElement("summary");
            summary.textContent = `查看完整问题（${message.content.length} 个字符）`;
            collapse.append(summary, bubble);
            body.append(label, collapse);
        } else {
            body.append(label, bubble);
        }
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

    row.append(body);
    return row;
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
    if (!message || isSending) {
        return;
    }

    isSending = true;
    elements.input.value = "";
    resizeTextarea();
    elements.sendButton.disabled = true;

    let conversation = null;
    let pendingMessage = null;
    try {
        conversation = await ensureConversation(message);
        conversation.messages.push({ id: createId(), role: "user", content: message });
        pendingMessage = { id: createId(), role: "assistant", content: "正在思考...", pending: true };
        conversation.messages.push(pendingMessage);
        render();

        const body = await requestJson(`/api/conversations/${conversation.id}/chat`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ message })
        });

        pendingMessage.pending = false;
        pendingMessage.content = body.answer || "模型没有返回有效内容，请稍后再试。";
        pendingMessage.references = Array.isArray(body.references) ? body.references : [];
        pendingMessage.aiGenerated = Boolean(body.aiGenerated);

        await loadConversationMessages(conversation);
        const savedAssistant = [...conversation.messages]
            .reverse()
            .find(item => item.role === "assistant");
        if (savedAssistant && body.runId) {
            savedAssistant.runId = body.runId;
        }
    } catch (error) {
        if (pendingMessage) {
            pendingMessage.pending = false;
            pendingMessage.content = "连接服务失败，请确认 MySQL、Redis 和后端已经启动。";
            pendingMessage.error = true;
        }
        showToast(error.message || "请求失败");
        console.error(error);
    } finally {
        isSending = false;
        elements.sendButton.disabled = false;
        render();
        elements.input.focus();
    }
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

    let result = escapeHtml(value);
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
    return EMOJI_FALLBACKS.reduce((result, item) => {
        const escapedEmoji = escapeHtml(item.emoji);
        const icon = `<span class="emoji-fallback emoji-${item.className}" role="img" aria-label="${item.label}">${item.symbol}</span>`;
        return result.split(escapedEmoji).join(icon);
    }, value);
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

elements.input.addEventListener("input", resizeTextarea);
elements.input.addEventListener("keydown", event => {
    if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
        event.preventDefault();
        elements.form.requestSubmit();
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
