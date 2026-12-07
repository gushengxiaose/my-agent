package com.cyong.myagent.application;

import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Durable retry state lives in MySQL; vector upserts are idempotent and run outside its transaction. */
@Service
public class KnowledgePublicationService {
    private static final Logger log = LoggerFactory.getLogger(KnowledgePublicationService.class);
    private final GeneratedKnowledgeJpaRepository repository;
    private final RagKnowledgeService rag;
    private final TransactionBoundary transactions;
    public KnowledgePublicationService(GeneratedKnowledgeJpaRepository repository, RagKnowledgeService rag,
                                       TransactionBoundary transactions) {
        this.repository = repository; this.rag = rag; this.transactions = transactions;
    }
    public synchronized boolean publish(String id) {
        var question = transactions.independent(() -> repository.findById(id)
                .filter(entity -> entity.getStatus() == KnowledgeReviewStatus.APPROVED)
                .map(entity -> entity.toDomain()).orElse(null));
        if (question == null) return true;
        String error = null;
        try { rag.indexQuestion(question); }
        catch (RuntimeException exception) { error = "VECTOR_INDEX_UNAVAILABLE"; }
        String result = error;
        transactions.independent(() -> {
            repository.findById(id).filter(entity -> entity.getStatus() == KnowledgeReviewStatus.APPROVED)
                    .ifPresent(entity -> {
                        if (result == null) entity.publicationSucceeded(); else entity.publicationFailed(result);
                        repository.save(entity);
                    });
            return null;
        });
        return result == null;
    }
    @Scheduled(fixedDelayString = "${my-agent.rag.publication-retry-ms:60000}", initialDelay = 60000)
    public void retryPending() {
        try {
            var ids = transactions.independent(() -> repository
                    .findTop20ByStatusAndPublicationStateOrderByCreatedAtAsc(KnowledgeReviewStatus.APPROVED, "RETRY_PENDING")
                    .stream().map(entity -> entity.getId()).toList());
            long deadline = System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos();
            for (String id : ids) {
                if (System.nanoTime() >= deadline) break;
                try { if (!publish(id)) break; } catch (RuntimeException exception) { log.warn("Publication retry deferred: {}", id); }
            }
        } catch (RuntimeException exception) { log.warn("Publication queue unavailable; retrying later"); }
    }
}
