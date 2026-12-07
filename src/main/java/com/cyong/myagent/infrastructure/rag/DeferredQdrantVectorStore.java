package com.cyong.myagent.infrastructure.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import java.util.List;

/** Defer schema I/O until the bounded vector executor is running, after lexical cache publication. */
public final class DeferredQdrantVectorStore extends QdrantVectorStore {
    private volatile boolean initialized;
    public DeferredQdrantVectorStore(Builder builder) { super(builder); }
    @Override public void afterPropertiesSet() { /* No network I/O during Spring bean creation. */ }
    private synchronized void initializeWhenNeeded() {
        if (initialized) return;
        try { super.afterPropertiesSet(); initialized = true; }
        catch (Exception error) { throw new IllegalStateException("向量集合暂不可用", error); }
    }
    @Override public void doAdd(List<Document> documents) {
        initializeWhenNeeded();
        try { super.doAdd(documents); }
        catch (RuntimeException error) { initialized = false; throw error; }
    }
    @Override public List<Document> doSimilaritySearch(SearchRequest request) {
        initializeWhenNeeded();
        try { return super.doSimilaritySearch(request); }
        catch (RuntimeException error) { initialized = false; throw error; }
    }
}
