package com.cyong.myagent.attachment.infrastructure;

import com.cyong.myagent.attachment.application.AttachmentProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.core.io.Resource;
import org.springframework.util.MimeTypeUtils;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SpringAiAttachmentAiClientTest {

    @SuppressWarnings("unchecked")
    @Test
    void shouldRouteImageRequestToDashScopeMultimodalEndpoint() throws Exception {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.PromptUserSpec user = mock(ChatClient.PromptUserSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        byte[] image = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47};

        given(builder.build()).willReturn(chatClient);
        given(chatClient.prompt()).willReturn(request);
        given(request.options(any(DashScopeChatOptions.class))).willReturn(request);
        given(request.user(any(Consumer.class))).willAnswer(invocation -> {
            Consumer<ChatClient.PromptUserSpec> consumer = invocation.getArgument(0);
            consumer.accept(user);
            return request;
        });
        given(request.call()).willReturn(response);
        given(response.content()).willReturn("识别到的职位要求");
        given(user.text(anyString())).willReturn(user);
        given(user.media(eq(MimeTypeUtils.parseMimeType("image/png")), any(Resource.class)))
                .willReturn(user);

        SpringAiAttachmentAiClient client = new SpringAiAttachmentAiClient(
                builder,
                new ObjectMapper(),
                new AttachmentProperties()
        );

        assertEquals("识别到的职位要求", client.extractImageText("job.png", "image/png", image));

        var options = org.mockito.ArgumentCaptor.forClass(DashScopeChatOptions.class);
        verify(request).options(options.capture());
        assertEquals("qwen-vl-plus", options.getValue().getModel());
        assertTrue(options.getValue().getMultiModel());

        var resource = org.mockito.ArgumentCaptor.forClass(Resource.class);
        verify(user).media(eq(MimeTypeUtils.parseMimeType("image/png")), resource.capture());
        assertArrayEquals(image, resource.getValue().getContentAsByteArray());
    }
}
