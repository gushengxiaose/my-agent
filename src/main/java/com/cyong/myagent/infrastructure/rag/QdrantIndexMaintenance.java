package com.cyong.myagent.infrastructure.rag;

import com.cyong.myagent.application.VectorIndexMaintenance;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class QdrantIndexMaintenance implements VectorIndexMaintenance {
    private static final int QDRANT_SCROLL_PAGE_SIZE = 100;
    private static final int QDRANT_DELETE_BATCH_SIZE = 100;
    private static final int QDRANT_OPERATION_TIMEOUT_SECONDS = 15;
    private final VectorStore vectorStore;
    private final String qdrantCollectionName;
    public QdrantIndexMaintenance(VectorStore vectorStore,
            @Value("${spring.ai.vectorstore.qdrant.collection-name:my-agent-knowledge}") String collection) {
        this.vectorStore = vectorStore; this.qdrantCollectionName = collection;
    }
    /**
     * VectorStore.add performs an upsert, but it cannot discover documents that
     * were removed from Markdown. Qdrant's native scroll/delete APIs close that
     * gap while keeping tests backed by SimpleVectorStore provider-neutral.
     */
    @Override public int deleteStalePoints(Set<String> currentKnowledgeIds) {
        Optional<QdrantClient> qdrantClient = vectorStore.getNativeClient();
        if (qdrantClient.isEmpty()) {
            return 0;
        }

        List<Points.PointId> stalePointIds = new ArrayList<>();
        Points.PointId offset = null;
        try {
            do {
                Points.ScrollPoints.Builder request = Points.ScrollPoints.newBuilder()
                        .setCollectionName(qdrantCollectionName)
                        .setLimit(QDRANT_SCROLL_PAGE_SIZE)
                        .setWithPayload(Points.WithPayloadSelector.newBuilder()
                                .setInclude(Points.PayloadIncludeSelector.newBuilder()
                                        .addFields("knowledgeId")
                                        .build())
                                .build());
                if (offset != null) {
                    request.setOffset(offset);
                }

                Points.ScrollResponse response = qdrantClient.get()
                        .scrollAsync(request.build())
                        .get(QDRANT_OPERATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                for (Points.RetrievedPoint point : response.getResultList()) {
                    String knowledgeId = payloadText(point.getPayloadMap().get("knowledgeId"));
                    if (!currentKnowledgeIds.contains(knowledgeId)) {
                        stalePointIds.add(point.getId());
                    }
                }
                offset = response.hasNextPageOffset()
                        ? response.getNextPageOffset()
                        : null;
            } while (offset != null);

            for (int start = 0; start < stalePointIds.size(); start += QDRANT_DELETE_BATCH_SIZE) {
                int end = Math.min(start + QDRANT_DELETE_BATCH_SIZE, stalePointIds.size());
                qdrantClient.get()
                        .deleteAsync(qdrantCollectionName, stalePointIds.subList(start, end))
                        .get(QDRANT_OPERATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
            return stalePointIds.size();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 索引同步被中断", exception);
        } catch (TimeoutException | java.util.concurrent.ExecutionException exception) {
            throw new IllegalStateException("Qdrant 索引同步失败", exception);
        }
    }

    private String payloadText(JsonWithInt.Value value) {
        if (value == null) {
            return null;
        }
        if (value.hasStringValue()) {
            return value.getStringValue();
        }
        if (value.hasIntegerValue()) {
            return String.valueOf(value.getIntegerValue());
        }
        if (value.hasDoubleValue()) {
            return String.valueOf(value.getDoubleValue());
        }
        if (value.hasBoolValue()) {
            return String.valueOf(value.getBoolValue());
        }
        return null;
    }

}
