package com.cyong.myagent.attachment.application;

public record AttachmentExtractedContent(
        String fileName,
        String contentType,
        String text,
        boolean image
) {
}
