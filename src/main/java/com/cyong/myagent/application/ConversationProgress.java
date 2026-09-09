package com.cyong.myagent.application;

/**
 * A user-facing progress update for a conversation request.
 *
 * <p>This describes observable application work only. It is deliberately not
 * a model reasoning trace.</p>
 */
public record ConversationProgress(String stage, String message) {
}
