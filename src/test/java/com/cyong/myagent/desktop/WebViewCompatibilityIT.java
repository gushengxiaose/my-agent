package com.cyong.myagent.desktop;

import com.sun.net.httpserver.HttpServer;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.web.WebView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;

/** Runs the installed JavaFX WebKit without showing an application window. */
@EnabledIfEnvironmentVariable(named = "RUN_WEBVIEW_IT", matches = "true")
class WebViewCompatibilityIT {
    @Test void nativeWebKitLoadsScriptsAndPreservesHistoryAcrossRender() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            byte[] body;
            if (path.startsWith("/api/")) body = "[]".getBytes(StandardCharsets.UTF_8);
            else {
                if (path.equals("/")) path = "/index.html";
                try (var input = getClass().getResourceAsStream("/static" + path)) {
                    if (input == null) { exchange.sendResponseHeaders(404, -1); exchange.close(); return; }
                    body = input.readAllBytes();
                }
                if (path.endsWith("app.js")) {
                    String source = new String(body, StandardCharsets.UTF_8);
                    source = source.replace("initialize();", "initialize().then(() => { window.__smokeReady = true; });");
                    body = source.getBytes(StandardCharsets.UTF_8);
                }
            }
            String type = path.endsWith(".js") ? "text/javascript" : path.endsWith(".css") ? "text/css"
                    : path.endsWith(".gif") ? "image/gif" : path.startsWith("/api/") ? "application/json" : "text/html";
            exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body); exchange.close();
        });
        server.start();
        var ready = new CountDownLatch(1);
        Platform.startup(ready::countDown);
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        try {
            var web = fx(() -> {
                var view = new WebView();
                var root = new StackPane(view);
                new Scene(root, 900, 850);
                root.resize(900, 850); root.applyCss(); root.layout();
                view.getEngine().load("http://127.0.0.1:" + server.getAddress().getPort() + "/?desktop=1");
                return view;
            });
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (!Boolean.TRUE.equals(fx(() -> web.getEngine().executeScript("window.__smokeReady === true")))) {
                if (System.nanoTime() > deadline) fail("WebView scripts failed to initialize; state="
                        + fx(() -> web.getEngine().getLoadWorker().getState()));
                Thread.sleep(50);
            }
            assertEquals("passed", fx(() -> web.getEngine().executeScript("""
                (function () {
                    conversations = [{ id: 'native', mode: 'interview', messages: [] }];
                    activeConversationId = 'native';
                    for (var i = 0; i < 100; i++) conversations[0].messages.push({ role: 'assistant', content: '**历史**' + i });
                    renderMessages();
                    var first = elements.messages.firstChild;
                    conversations[0].messages.push({ role: 'assistant', content: '**新答案**<img onerror="window.__xss=1">' });
                    renderMessages();
                    if (first !== elements.messages.firstChild) throw new Error('History rebuilt');
                    if (elements.messages.children.length !== 101) throw new Error('Messages missing');
                    if (window.__xss) throw new Error('Unsafe markdown');
                    interviewSession = { status: 'WAITING_FOR_ANSWER', currentQuestion: {} };
                    renderInterviewEvaluation({ source: 'FALLBACK', totalScore: 60 });
                    if (!elements.nextInterviewButton.hidden) throw new Error('Fallback advanced');
                    return 'passed';
                })()
                """)));
        } finally { server.stop(0); Platform.exit(); }
    }
    private static <T> T fx(Supplier<T> work) throws Exception {
        var task = new FutureTask<T>(work::get);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }
}
