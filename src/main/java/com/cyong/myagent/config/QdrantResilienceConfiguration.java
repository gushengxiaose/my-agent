package com.cyong.myagent.config;

import com.cyong.myagent.infrastructure.rag.DeferredQdrantVectorStore;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.vectorstore.type", havingValue = "qdrant")
@EnableConfigurationProperties(QdrantVectorStoreProperties.class)
public class QdrantResilienceConfiguration {
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(QdrantClient.class)
    QdrantClient qdrantClient(QdrantVectorStoreProperties properties,
                             @Value("${my-agent.timeouts.vector:15s}") Duration timeout) {
        // The fourth argument disables the eager compatibility probe; calls remain bounded by the RPC timeout.
        var builder = QdrantGrpcClient.newBuilder(properties.getHost(), properties.getPort(), properties.isUseTls(), false)
                .withTimeout(timeout);
        if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) builder.withApiKey(properties.getApiKey());
        return new QdrantClient(builder.build());
    }
    @Bean
    QdrantVectorStore resilientVectorStore(QdrantClient client, EmbeddingModel embedding,
                                         QdrantVectorStoreProperties properties) {
        return new DeferredQdrantVectorStore(QdrantVectorStore.builder(client, embedding)
                .collectionName(properties.getCollectionName()).initializeSchema(properties.isInitializeSchema()));
    }
}
