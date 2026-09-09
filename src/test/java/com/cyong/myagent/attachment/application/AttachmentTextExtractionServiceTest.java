package com.cyong.myagent.attachment.application;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AttachmentTextExtractionServiceTest {

    private final AttachmentAiClient aiClient = new HeuristicAttachmentAiClient();
    private final AttachmentTextExtractionService service = new AttachmentTextExtractionService(
            aiClient,
            new AttachmentProperties()
    );

    @Test
    void shouldExtractUtf8TextFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.txt",
                "text/plain",
                "项目经历：使用 Spring Boot 和 Redis".getBytes(StandardCharsets.UTF_8)
        );

        AttachmentExtractedContent result = service.extract(file);

        assertEquals("resume.txt", result.fileName());
        assertEquals("项目经历：使用 Spring Boot 和 Redis", result.text());
    }

    @Test
    void shouldRejectFileWhoseSignatureDoesNotMatchExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "not a pdf".getBytes(StandardCharsets.UTF_8));

        assertThrows(InvalidAttachmentException.class, () -> service.extract(file));
    }
}
