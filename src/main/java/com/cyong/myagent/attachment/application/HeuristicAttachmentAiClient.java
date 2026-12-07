package com.cyong.myagent.attachment.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnExpression("'${spring.ai.model.chat:none}' == 'none' or '${spring.ai.model.chat:none}' == 'ollama'")
public class HeuristicAttachmentAiClient implements AttachmentAiClient {

    @Override
    public String extractImageText(String fileName, String contentType, byte[] content) {
        throw new AttachmentProcessingException("当前环境未启用视觉模型，无法识别图片文字");
    }

    @Override
    public AttachmentContentAnalysis analyze(String instruction, String fileName, String extractedText) {
        return AttachmentHeuristics.analyze(instruction, extractedText);
    }
}
