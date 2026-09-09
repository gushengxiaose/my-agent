package com.cyong.myagent.attachment.application;

/**
 * A user-visible attachment processing stage, not a model reasoning trace.
 */
public record AttachmentProgress(String stage, String message) {
}
