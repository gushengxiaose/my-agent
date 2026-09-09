package com.cyong.myagent.attachment.application;

public interface AttachmentAiClient {

    String extractImageText(String fileName, String contentType, byte[] content);

    AttachmentContentAnalysis analyze(String instruction, String fileName, String extractedText);
}
