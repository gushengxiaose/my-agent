package com.cyong.myagent.application;

import com.cyong.myagent.domain.ConversationMessage;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "dashscope")
public class QwenChatService {

    private static final String SYSTEM_PROMPT = """
            你是 my-agent，一名运行在用户桌面的 Java 学习与面试助手。
            你的语言理解和回答能力由阿里云通义千问模型提供。
            当用户询问“你是谁”“你是什么模型”或类似身份问题时，明确说明：
            你是 my-agent，底层对话能力来自阿里云通义千问；不要声称自己是 ChatGPT 或其他模型。
            请优先用中文回答，表达清晰、结构化，适合面试复述。
            如果用户问的不是 Java 面试问题，也可以正常对话，但回答要简洁。
            历史消息只用于理解当前对话；如果当前问题与历史主题不同，必须以当前问题为准，不能复制上一轮题目或答案来冒充当前回答。
            当系统没有提供匹配的本地知识库引用时，直接基于当前问题回答，并明确说明相关内容是 AI 生成的，不要声称答案来自本地题库。
            """;

    private final ChatClient chatClient;

    public QwenChatService(ChatClient.Builder chatClientBuilder,
                           ToolCallbackProvider toolCallbackProvider) {
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(toolCallbackProvider)
                .build();
    }

    public String chat(String message) {
        return chat(message, List.of());
    }

    public String chat(String message, List<ConversationMessage> history) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }

        var prompt = chatClient.prompt();
        String answer;
        if (history == null || history.isEmpty()) {
            answer = prompt.user(message).call().content();
        } else {
            List<Message> messages = new ArrayList<>();
            for (ConversationMessage historyMessage : history) {
                if ("user".equals(historyMessage.role())) {
                    messages.add(new UserMessage(historyMessage.content()));
                } else if ("assistant".equals(historyMessage.role())) {
                    messages.add(new AssistantMessage(historyMessage.content()));
                }
            }
            messages.add(new UserMessage(message));
            answer = prompt.messages(messages).call().content();
        }

        if (answer == null || answer.isBlank()) {
            return "千问模型没有返回有效内容，请稍后再试。";
        }

        return answer.trim();
    }
}
