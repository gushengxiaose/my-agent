package com.cyong.myagent.infrastructure.rag;

import com.cyong.myagent.config.QdrantResilienceConfiguration;
import io.qdrant.client.QdrantClient;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QdrantStartupTest {
    @Test void automaticSchemaInitializationCannotFailApplicationStartup() {
        var client = mock(QdrantClient.class);
        var embedding = mock(EmbeddingModel.class);
        when(embedding.dimensions()).thenReturn(3);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(QdrantVectorStoreAutoConfiguration.class))
                .withUserConfiguration(QdrantResilienceConfiguration.class)
                .withBean(QdrantClient.class, () -> client)
                .withBean(EmbeddingModel.class, () -> embedding)
                .withPropertyValues("spring.ai.vectorstore.type=qdrant", "spring.ai.vectorstore.qdrant.initialize-schema=true")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertEquals(1, context.getBeansOfType(VectorStore.class).size());
                    assertInstanceOf(DeferredQdrantVectorStore.class, context.getBean(VectorStore.class));
                    verifyNoInteractions(client);
                });
    }
}
