package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.rag.InterviewQuestionDocumentMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagReliabilityTest {
    private InterviewQuestion question(int id) {
        return new InterviewQuestion("java-basic-" + id, id, "java-basic", "HashMap 原理 " + id,
                "Java 基础", "中等", List.of("HashMap"), List.of("数组"), "数组", "哈希数组");
    }
    @Test void concurrentPublicationAndRetriesDoNotLoseOrDuplicateQuestions() throws Exception {
        var store = mock(VectorStore.class);
        var rag = new RagKnowledgeService(List::of, new InterviewQuestionDocumentMapper(), store, mock(VectorIndexMaintenance.class));
        rag.indexKnowledgeBase();
        var pool = Executors.newFixedThreadPool(8);
        var start = new CountDownLatch(1);
        try {
            var futures = new ArrayList<Future<?>>();
            for (int i = 1; i <= 8; i++) {
                int id = i;
                futures.add(pool.submit(() -> { start.await(); rag.indexQuestion(question(id)); return null; }));
            }
            start.countDown();
            for (var future : futures) future.get(10, TimeUnit.SECONDS);
            rag.indexQuestion(question(1));
            assertEquals(8, rag.knowledgeCount());
        } finally { pool.shutdownNow(); }
    }
    @Test void localKnowledgeSurvivesStartupAndRetrievalFailures() {
        var store = mock(VectorStore.class);
        doThrow(new IllegalStateException("offline")).when(store).add(anyList());
        var rag = new RagKnowledgeService(() -> List.of(question(1)), new InterviewQuestionDocumentMapper(), store, mock(VectorIndexMaintenance.class));
        assertDoesNotThrow(rag::indexKnowledgeBase);
        assertFalse(rag.isVectorReady());
        assertEquals("java-basic-1", rag.retrieveQuestion("HashMap 原理").get(0).id());
        doNothing().when(store).add(anyList());
        rag.retryIndexIfDegraded();
        when(store.similaritySearch(any(SearchRequest.class))).thenThrow(new IllegalStateException("offline"));
        assertEquals("java-basic-1", rag.retrieveQuestion("HashMap 原理").get(0).id());
        assertFalse(rag.isVectorReady());
    }
}
