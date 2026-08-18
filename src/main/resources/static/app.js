const DEFAULT_MODE = "interview";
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

const elements = {
    sidebar: document.querySelector("#sidebar"),
    sidebarBackdrop: document.querySelector("#sidebarBackdrop"),
    sidebarClose: document.querySelector("#sidebarClose"),
    menuButton: document.querySelector("#menuButton"),
    newChatButton: document.querySelector("#newChatButton"),
    clearHistoryButton: document.querySelector("#clearHistoryButton"),
    historyList: document.querySelector("#historyList"),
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
        const empty = document.createElement("div");
        empty.className = "history-empty";
        empty.textContent = "还没有聊天记录";
        elements.historyList.append(empty);
        return;
    }

    conversations
        .slice()
        .sort((a, b) => new Date(b.updatedAt) - new Date(a.updatedAt))
        .forEach(conversation => {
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
            elements.historyList.append(item);
        });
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
    const bubble = document.createElement("div");
    bubble.className = "bubble";
    bubble.textContent = message.content;
    body.append(label, bubble);

    if (Array.isArray(message.references) && message.references.length > 0) {
        const references = document.createElement("div");
        references.className = "references";
        const heading = document.createElement("strong");
        heading.textContent = "本地题库参考";
        references.append(heading);
        message.references.forEach(reference => {
            const line = document.createElement("div");
            line.textContent = `#${reference.id} ${reference.title}`;
            references.append(line);
        });
        body.append(references);
    }

    row.append(body);
    return row;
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

        await loadConversationMessages(conversation);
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

render();
initialize();
