package com.cyong.myagent.infrastructure.rag;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.*;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_DEPENDENCY_IT", matches = "true")
class QdrantVectorIT {
    @Test void upsertAndStaleCleanupUseOnlyDisposableCollection() throws Exception {
        String collection = "my_agent_it_" + UUID.randomUUID().toString().replace("-", "");
        var client = new QdrantClient(QdrantGrpcClient.newBuilder("127.0.0.1", 16334, false).build());
        try {
            var vectors = QdrantVectorStore.builder(client, new FixedEmbedding())
                    .collectionName(collection).initializeSchema(true).build();
            vectors.afterPropertiesSet();
            var keep = new Document(UUID.randomUUID().toString(), "HashMap 数组", Map.of("knowledgeId", "keep"));
            var stale = new Document(UUID.randomUUID().toString(), "已删除题目", Map.of("knowledgeId", "stale"));
            vectors.add(List.of(keep, stale));
            vectors.add(List.of(keep));
            assertEquals(2, vectors.similaritySearch(SearchRequest.builder().query("HashMap").topK(10).build()).size());
            assertEquals(1, new QdrantIndexMaintenance(vectors, collection).deleteStalePoints(Set.of("keep")));
            var found = vectors.similaritySearch(SearchRequest.builder().query("HashMap").topK(10).build());
            assertEquals(1, found.size());
            assertEquals("keep", found.get(0).getMetadata().get("knowledgeId"));
        } finally {
            try { client.deleteCollectionAsync(collection).get(10, TimeUnit.SECONDS); }
            finally { client.close(); }
        }
    }
    private static class FixedEmbedding implements EmbeddingModel {
        public int dimensions() { return 3; }
        public float[] embed(Document document) { return new float[]{1, 0, 0}; }
        public EmbeddingResponse call(EmbeddingRequest request) {
            return new EmbeddingResponse(IntStream.range(0, request.getInstructions().size())
                    .mapToObj(i -> new Embedding(new float[]{1, 0, 0}, i)).toList());
        }
    }
}
