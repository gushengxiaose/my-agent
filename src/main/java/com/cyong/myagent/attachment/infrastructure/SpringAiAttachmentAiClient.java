package com.cyong.myagent.attachment.infrastructure;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.cyong.myagent.attachment.application.AttachmentAiClient;
import com.cyong.myagent.attachment.application.AttachmentContentAnalysis;
import com.cyong.myagent.attachment.application.AttachmentHeuristics;
import com.cyong.myagent.attachment.application.AttachmentKnowledgeCandidate;
import com.cyong.myagent.attachment.application.AttachmentProcessingException;
import com.cyong.myagent.attachment.application.AttachmentProperties;
import com.cyong.myagent.attachment.domain.AttachmentType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

import java.util.List;
import java.util.Locale;

@Service
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "dashscope")
public class SpringAiAttachmentAiClient implements AttachmentAiClient {

    private static final String ANALYSIS_PROMPT = """
            你是 Java 面试资料分析器。根据用户指令、文件名和文件正文判断资料类型并提取内容。
            只能依据文件正文，不得补写正文中没有的答案或经历。
            type 只能是 JOB_POSTING、RESUME、INTERVIEW_KNOWLEDGE、UNKNOWN。
            JOB_POSTING 和 RESUME：提取适合用于匹配 Java 面试题的具体技术知识点。
            INTERVIEW_KNOWLEDGE：仅把正文中同时存在明确题目和答案的内容拆成 candidates；没有答案的题目不要导入。
            返回纯 JSON，不要 Markdown，不要解释，结构必须是：
            {
              "type":"RESUME",
              "summary":"一句话摘要",
              "knowledgePoints":["Java 并发"],
              "candidates":[{
                "title":"题目",
                "category":"分类",
                "difficulty":"简单/中等/困难/待审核",
                "tags":["标签"],
                "keywords":["关键词"],
                "shortAnswer":"文件中的简短答案",
                "detailedAnswer":"文件中的完整答案"
              }]
            }

            用户指令：%s
            文件名：%s
            文件正文：
            %s
            """;

    @org.springframework.beans.factory.annotation.Autowired
    private com.cyong.myagent.application.ExternalCalls externalCalls;
    private <T> T modelCall(java.util.function.Supplier<T> action) {
        return externalCalls == null ? action.get() : externalCalls.model(action);
    }

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final AttachmentProperties properties;

    public SpringAiAttachmentAiClient(ChatClient.Builder builder,
                                      ObjectMapper objectMapper,
                                      AttachmentProperties properties) {
        this.chatClient = builder.build();
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Override
    public String extractImageText(String fileName, String contentType, byte[] content) {
        try {
            ByteArrayResource resource = new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return fileName;
                }
            };
            DashScopeChatOptions options = DashScopeChatOptions.builder()
                    .model(properties.getVisionModel())
                    // Spring AI Alibaba selects DashScope's multimodal endpoint through this flag.
                    .multiModel(true)
                    .temperature(0.0)
                    .build();
            String result = modelCall(() -> chatClient.prompt()
                    .options(options)
                    .user(user -> user
                            .text("完整提取图片中的所有可见文字，保持原有顺序。只返回提取出的文字，不要解释。")
                            .media(MimeTypeUtils.parseMimeType(contentType), resource))
                    .call()
                    .content());
            if (result == null || result.isBlank()) {
                throw new AttachmentProcessingException("视觉模型没有识别出图片文字");
            }
            return result.trim();
        } catch (AttachmentProcessingException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            if (Thread.currentThread().isInterrupted()) throw exception;
            throw new AttachmentProcessingException("图片识别失败，请检查 DashScope 视觉模型配置", exception);
        }
    }

    @Override
    public AttachmentContentAnalysis analyze(String instruction, String fileName, String extractedText) {
        String textForModel = extractedText.length() <= 40_000
                ? extractedText
                : extractedText.substring(0, 40_000);
        try {
            String output = modelCall(() -> chatClient.prompt()
                    .user(ANALYSIS_PROMPT.formatted(
                            instruction == null ? "" : instruction,
                            fileName,
                            textForModel
                    ))
                    .call()
                    .content());
            return parse(output);
        } catch (RuntimeException exception) {
            if (Thread.currentThread().isInterrupted()) throw exception;
            return AttachmentHeuristics.analyze(instruction, extractedText);
        }
    }

    private AttachmentContentAnalysis parse(String output) {
        if (output == null || output.isBlank()) {
            throw new IllegalArgumentException("模型未返回附件分析结果");
        }
        int start = output.indexOf('{');
        int end = output.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("附件分析结果不是 JSON");
        }
        try {
            ModelAnalysis parsed = objectMapper.readValue(output.substring(start, end + 1), ModelAnalysis.class);
            AttachmentType type = parseType(parsed.type());
            List<String> points = parsed.knowledgePoints() == null
                    ? List.of()
                    : parsed.knowledgePoints().stream()
                    .filter(item -> item != null && !item.isBlank())
                    .map(String::trim)
                    .distinct()
                    .limit(30)
                    .toList();
            List<AttachmentKnowledgeCandidate> candidates = parsed.candidates() == null
                    ? List.of()
                    : parsed.candidates().stream()
                    .filter(this::validCandidate)
                    .limit(properties.getMaxImportedQuestions())
                    .toList();
            return new AttachmentContentAnalysis(type, parsed.summary(), points, candidates);
        } catch (Exception exception) {
            throw new IllegalArgumentException("无法解析附件分析 JSON", exception);
        }
    }

    private boolean validCandidate(AttachmentKnowledgeCandidate candidate) {
        return candidate != null
                && candidate.title() != null
                && !candidate.title().isBlank()
                && candidate.detailedAnswer() != null
                && !candidate.detailedAnswer().isBlank();
    }

    private AttachmentType parseType(String value) {
        if (value == null || value.isBlank()) {
            return AttachmentType.UNKNOWN;
        }
        try {
            return AttachmentType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return AttachmentType.UNKNOWN;
        }
    }

    private record ModelAnalysis(
            String type,
            String summary,
            List<String> knowledgePoints,
            List<AttachmentKnowledgeCandidate> candidates
    ) {
    }
}
