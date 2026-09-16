/* Original attachments stay in this browser; the server stores analysis messages only. */
window.AttachmentPreview = (() => {
    const panel = document.querySelector("#attachmentPreview");
    const content = document.querySelector("#attachmentPreviewContent");
    const title = document.querySelector("#attachmentPreviewTitle");
    const meta = document.querySelector("#attachmentPreviewMeta");
    const hint = document.querySelector("#attachmentPreviewHint");
    const download = document.querySelector("#attachmentPreviewDownload");
    const textToggle = document.querySelector("#attachmentPreviewText");
    const closeButton = document.querySelector("#attachmentPreviewClose");
    const memory = new Map();
    let urls = new Map();
    let database;
    let previewVersion = 0;
    let opener;
    let activeFile;

    const extension = name => String(name).split(".").pop().toLowerCase();
    const isImage = name => /^(png|jpe?g|webp)$/.test(extension(name));
    const key = (conversationId, runId) => JSON.stringify([conversationId, runId]);

    function sizeLabel(size) {
        if (!Number.isFinite(size)) return "原文件未保存在此浏览器";
        if (size < 1024) return `${size} B`;
        if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`;
        return `${(size / (1024 * 1024)).toFixed(2)} MB`;
    }

    function metadata(item) {
        return `${extension(item.name).toUpperCase()} · ${sizeLabel(item.file?.size)}`;
    }

    function objectUrl(file) {
        if (!urls.has(file)) {
            // Use a known media type for browser preview, even when the file picker supplied none.
            const type = { pdf: "application/pdf", png: "image/png", jpg: "image/jpeg",
                jpeg: "image/jpeg", webp: "image/webp" }[extension(file.name)];
            urls.set(file, URL.createObjectURL(type ? file.slice(0, file.size, type) : file));
        }
        return urls.get(file);
    }

    function close(restoreFocus = true) {
        previewVersion++;
        panel.hidden = true;
        document.querySelector(".app-shell").classList.remove("preview-open");
        content.replaceChildren();
        download.removeAttribute("href");
        activeFile = null;
        if (restoreFocus && opener?.isConnected) opener.focus();
        opener = null;
    }

    function release() {
        close(false);
        urls.forEach(url => URL.revokeObjectURL(url));
        urls = new Map();
    }

    function retain(files) {
        const keep = new Set([...files, activeFile]);
        urls.forEach((url, file) => {
            if (!keep.has(file)) {
                URL.revokeObjectURL(url);
                urls.delete(file);
            }
        });
    }

    function paragraph(text) {
        const node = document.createElement("p");
        node.className = "attachment-preview-notice";
        node.textContent = text;
        return node;
    }

    function readText(file) {
        return new Promise((resolve, reject) => {
            const reader = new FileReader();
            reader.onload = () => resolve(reader.result);
            reader.onerror = () => reject(new Error("无法读取文件内容"));
            reader.readAsText(file);
        });
    }

    async function open(item, trigger) {
        const version = ++previewVersion;
        activeFile = item.file;
        opener = trigger;
        title.textContent = item.name;
        title.title = item.name;
        meta.textContent = metadata(item);
        hint.textContent = "附件预览";
        content.replaceChildren();
        download.hidden = !item.file;
        const browserPdf = extension(item.name) === "pdf"
            && new URLSearchParams(window.location.search).get("desktop") !== "1";
        textToggle.hidden = !(browserPdf && item.file && item.extractedText);
        textToggle.textContent = item.textOnly ? "原文预览" : "文字摘要";
        textToggle.onclick = () => open({ ...item, textOnly: !item.textOnly }, trigger);
        download.removeAttribute("href");
        panel.hidden = false;
        document.querySelector(".app-shell").classList.add("preview-open");
        closeButton.focus();
        if (!item.file) {
            content.append(paragraph("此附件的原文件未保存在当前浏览器。重新选择原文件即可预览；已有分析结果仍可在对话中查看。"));
            return;
        }
        const url = objectUrl(item.file);
        download.href = url;
        download.download = item.name;
        if (isImage(item.name)) {
            hint.textContent = "原图预览";
            const image = document.createElement("img");
            image.className = "attachment-preview-image";
            image.alt = item.name;
            image.src = url;
            image.onerror = () => {
                if (version === previewVersion) content.replaceChildren(paragraph("图片无法预览，请下载原文件查看。"));
            };
            content.append(image);
        } else if (browserPdf && !item.textOnly) {
            hint.textContent = "PDF 预览 · 若未显示，可下载查看";
            const frame = document.createElement("iframe");
            frame.title = `PDF 预览：${item.name}`;
            frame.className = "attachment-preview-pdf";
            frame.src = `${url}#view=FitH&zoom=page-width&navpanes=0`;
            content.append(frame);
        } else if (/^(txt|md)$/.test(extension(item.name))) {
            hint.textContent = "原文预览";
            content.append(paragraph("正在读取文件…"));
            try {
                // Bound rendered text, while keeping the original download intact.
                const truncated = item.file.size > 512 * 1024;
                const text = await readText(item.file.slice(0, 512 * 1024));
                if (version !== previewVersion) return;
                const pre = document.createElement("pre");
                pre.textContent = text;
                content.replaceChildren(pre);
                if (truncated) content.prepend(paragraph("文件较长，仅预览前 512 KB；可下载查看全文。"));
            } catch {
                if (version === previewVersion) content.replaceChildren(paragraph("无法读取文本，请下载原文件查看。"));
            }
        } else {
            hint.textContent = extension(item.name) === "pdf" ? "PDF 内容摘要" : "Word 内容摘要";
            content.append(paragraph(item.extractedText
                ? "以下是分析时提取的内容摘要，不包含原文排版。完整内容请下载查看。"
                : "此格式暂不支持原文预览。发送并完成分析后可查看提取的内容摘要，也可下载原文件。"));
            if (item.extractedText) {
                const pre = document.createElement("pre");
                pre.textContent = item.extractedText;
                content.append(pre);
            }
        }
    }

    function card(item, compact = false) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "attachment-card";
        button.title = `预览 ${item.name}`;
        button.setAttribute("aria-label", `预览附件：${item.name}`);
        button.setAttribute("aria-controls", "attachmentPreview");
        if (isImage(item.name) && item.file) {
            button.classList.add(compact ? "attachment-card-compact" : "attachment-card-image");
            const image = document.createElement("img");
            image.src = objectUrl(item.file);
            image.alt = item.name;
            button.append(image);
        } else {
            const icon = document.createElement("span");
            icon.className = "attachment-file-icon";
            icon.setAttribute("aria-hidden", "true");
            icon.textContent = extension(item.name).toUpperCase();
            button.append(icon);
        }
        const caption = document.createElement("span");
        caption.className = "attachment-card-caption";
        const name = document.createElement("strong");
        name.textContent = item.name;
        const detail = document.createElement("span");
        detail.textContent = metadata(item);
        caption.append(name, detail);
        button.append(caption);
        button.addEventListener("click", () => open(item, button));
        return button;
    }

    function db() {
        if (!database) database = new Promise((resolve, reject) => {
            const request = indexedDB.open("my-agent-attachment-previews", 1);
            request.onupgradeneeded = () => {
                const store = request.result.createObjectStore("attachments", { keyPath: "id" });
                store.createIndex("conversationId", "conversationId");
            };
            request.onsuccess = () => resolve(request.result);
            request.onerror = () => reject(request.error);
            request.onblocked = () => reject(new Error("附件缓存被其他页面占用"));
        });
        return database;
    }

    async function transaction(mode, operation) {
        const connection = await db();
        return new Promise((resolve, reject) => {
            const tx = connection.transaction("attachments", mode);
            const request = operation(tx.objectStore("attachments"));
            tx.oncomplete = () => resolve(request?.result);
            tx.onabort = () => reject(tx.error || new Error("附件缓存不可用"));
            tx.onerror = () => reject(tx.error);
        });
    }

    async function save(conversationId, runId, file, extractedText) {
        const item = { id: key(conversationId, runId), conversationId, runId,
            name: file.name, file, extractedText: extractedText || "" };
        memory.set(item.id, item);
        await transaction("readwrite", store => store.put(item));
        memory.delete(item.id);
    }

    async function hydrate(conversation) {
        let items;
        try {
            items = await transaction("readonly", store => store.index("conversationId").getAll(conversation.id));
        } catch { items = []; }
        const byRun = new Map(items.map(item => [item.runId, item]));
        memory.forEach(item => {
            if (item.conversationId === conversation.id) byRun.set(item.runId, item);
        });
        conversation.messages.forEach((message, index, messages) => {
            if (message.role !== "user") return;
            const assistant = messages[index + 1];
            if (assistant?.role === "assistant" && byRun.has(assistant.runId)) {
                message.attachment = byRun.get(assistant.runId);
            }
        });
    }

    async function remove(conversationId) {
        release();
        memory.forEach((item, id) => {
            if (conversationId == null || item.conversationId === conversationId) memory.delete(id);
        });
        try {
            await transaction("readwrite", store => {
                if (conversationId == null) return store.clear();
                const request = store.index("conversationId").openCursor(IDBKeyRange.only(conversationId));
                request.onsuccess = () => {
                    const cursor = request.result;
                    if (cursor) { cursor.delete(); cursor.continue(); }
                };
            });
        } catch { /* Cache availability must not block conversation deletion. */ }
    }

    function messageParts(message) {
        const text = String(message.content || "");
        // Legacy messages contain only this marker. Preserve a file card without pretending we have the file.
        const match = text.match(/^\[附件：([^\r\n]+)\](?:\r?\n|$)/);
        return { item: message.attachment || (match ? { name: match[1] } : null),
            text: match ? text.slice(match[0].length) : text };
    }

    closeButton.addEventListener("click", () => close());
    document.addEventListener("keydown", event => {
        if (event.key === "Escape" && !panel.hidden) { event.preventDefault(); close(); }
    });
    window.addEventListener("pagehide", release);
    return { card, close, release, retain, save, hydrate, remove, messageParts };
})();
