package com.cyong.myagent.config;

import com.cyong.myagent.application.QwenChatService;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static org.mockito.Mockito.mock;

@Configuration(proxyBeanMethods = false)
@Profile("test")
public class TestAiConfiguration {

    @Bean
    EmbeddingModel embeddingModel() {
        return new DeterministicEmbeddingModel();
    }

    @Bean
    QwenChatService qwenChatService() {
        return mock(QwenChatService.class);
    }

    private static final class DeterministicEmbeddingModel implements EmbeddingModel {

        private static final List<String> TOPICS = List.of(
                "concurrenthashmap", "hashmap", "arraylist", "linkedlist",
                "stringbuilder", "stringbuffer", "string", "线程池", "synchronized",
                "reentrantlock", "threadlocal", "volatile", "垃圾回收", "jvm",
                "spring boot", "springboot", "自动配置", "spring", "redis", "mysql",
                "缓存击穿", "缓存穿透", "缓存雪崩", "索引", "事务隔离", "事务",
                "集合", "单例", "设计模式", "分布式", "消息队列", "锁"
        );

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            List<Embedding> embeddings = IntStream.range(0, request.getInstructions().size())
                    .mapToObj(index -> new Embedding(vectorize(request.getInstructions().get(index)), index))
                    .toList();
            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return vectorize(document.getText());
        }

        @Override
        public int dimensions() {
            return TOPICS.size() + 1;
        }

        private float[] vectorize(String text) {
            String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
            float[] vector = new float[dimensions()];
            boolean matched = false;
            for (int index = 0; index < TOPICS.size(); index++) {
                if (normalized.contains(TOPICS.get(index))) {
                    vector[index] = 1.0f;
                    matched = true;
                }
            }
            if (!matched) {
                vector[TOPICS.size()] = 1.0f;
            }
            return vector;
        }
    }
}
