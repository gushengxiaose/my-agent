package com.cyong.myagent.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.function.Supplier;

/** Explicit short transaction boundaries, including errors raised at commit. */
@Component
public class TransactionBoundary {
    private final TransactionTemplate required;
    private final TransactionTemplate independent;
    public TransactionBoundary(PlatformTransactionManager manager) {
        required = new TransactionTemplate(manager);
        independent = new TransactionTemplate(manager);
        independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    public <T> T required(Supplier<T> action) { return required.execute(status -> action.get()); }
    public <T> T independent(Supplier<T> action) { return independent.execute(status -> action.get()); }
}
