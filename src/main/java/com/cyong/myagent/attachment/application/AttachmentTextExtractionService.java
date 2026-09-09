package com.cyong.myagent.attachment.application;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
public class AttachmentTextExtractionService {

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "webp", "txt", "md", "pdf", "docx"
    );

    private final AttachmentAiClient aiClient;
    private final AttachmentProperties properties;

    public AttachmentTextExtractionService(AttachmentAiClient aiClient,
                                           AttachmentProperties properties) {
        this.aiClient = aiClient;
        this.properties = properties;
    }

    public AttachmentExtractedContent extract(MultipartFile file) {
        String fileName = validate(file);
        String extension = extension(fileName);
        String contentType = resolveContentType(file.getContentType(), extension);
        try {
            byte[] bytes = file.getBytes();
            validateSignature(extension, bytes);
            boolean image = Set.of("png", "jpg", "jpeg", "webp").contains(extension);
            String text = switch (extension) {
                case "png", "jpg", "jpeg", "webp" -> aiClient.extractImageText(fileName, contentType, bytes);
                case "txt", "md" -> decodeText(bytes);
                case "pdf" -> extractPdf(bytes);
                case "docx" -> extractDocx(bytes);
                default -> throw new InvalidAttachmentException("不支持的文件类型: " + extension);
            };
            String normalized = normalizeExtractedText(text);
            if (normalized.isBlank()) {
                throw new AttachmentProcessingException("文件中没有提取到可分析的文字");
            }
            if (normalized.length() > properties.getMaxExtractedCharacters()) {
                normalized = normalized.substring(0, properties.getMaxExtractedCharacters());
            }
            return new AttachmentExtractedContent(fileName, contentType, normalized, image);
        } catch (InvalidAttachmentException | AttachmentProcessingException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AttachmentProcessingException("读取上传文件失败", exception);
        }
    }

    public String validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidAttachmentException("请选择要上传的文件");
        }
        if (file.getSize() > properties.getMaxFileSize().toBytes()) {
            throw new InvalidAttachmentException("文件不能超过 " + properties.getMaxFileSize().toMegabytes() + " MB");
        }
        String fileName = cleanFileName(file.getOriginalFilename());
        String extension = extension(fileName);
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new InvalidAttachmentException("仅支持 PNG、JPG、WebP、TXT、MD、PDF 和 DOCX 文件");
        }
        return fileName;
    }

    private String cleanFileName(String originalFilename) {
        String fileName = StringUtils.cleanPath(originalFilename == null ? "" : originalFilename.trim());
        if (fileName.isBlank() || fileName.contains("..")) {
            throw new InvalidAttachmentException("文件名无效");
        }
        int separator = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\'));
        return separator >= 0 ? fileName.substring(separator + 1) : fileName;
    }

    private String extension(String fileName) {
        int index = fileName.lastIndexOf('.');
        return index < 0 ? "" : fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private String resolveContentType(String declaredContentType, String extension) {
        return switch (extension) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "webp" -> "image/webp";
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "md" -> "text/markdown";
            default -> declaredContentType == null || declaredContentType.isBlank()
                    ? "text/plain"
                    : declaredContentType;
        };
    }

    private void validateSignature(String extension, byte[] bytes) {
        boolean valid = switch (extension) {
            case "png" -> startsWith(bytes, new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47});
            case "jpg", "jpeg" -> startsWith(bytes, new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff});
            case "webp" -> bytes.length >= 12
                    && ascii(bytes, 0, 4).equals("RIFF")
                    && ascii(bytes, 8, 4).equals("WEBP");
            case "pdf" -> startsWith(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII));
            case "docx" -> startsWith(bytes, new byte[]{0x50, 0x4b});
            default -> true;
        };
        if (!valid) {
            throw new InvalidAttachmentException("文件内容与扩展名不匹配");
        }
    }

    private boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (value[index] != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private String ascii(byte[] bytes, int start, int length) {
        return new String(bytes, start, length, StandardCharsets.US_ASCII);
    }

    private String decodeText(byte[] bytes) {
        try {
            String decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            return decoded.startsWith("\ufeff") ? decoded.substring(1) : decoded;
        } catch (CharacterCodingException exception) {
            try {
                return java.nio.charset.Charset.forName("GB18030").newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes))
                        .toString();
            } catch (CharacterCodingException fallbackException) {
                throw new InvalidAttachmentException("文本文件必须使用 UTF-8 或 GB18030 编码", fallbackException);
            }
        }
    }

    private String extractPdf(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                throw new InvalidAttachmentException("暂不支持加密 PDF");
            }
            return new PDFTextStripper().getText(document);
        } catch (InvalidAttachmentException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new AttachmentProcessingException("PDF 文字提取失败；扫描版 PDF 请先转成图片上传", exception);
        }
    }

    private String extractDocx(byte[] bytes) {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        } catch (IOException | RuntimeException exception) {
            throw new AttachmentProcessingException("DOCX 文字提取失败", exception);
        }
    }

    private String normalizeExtractedText(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\u0000", "")
                .replaceAll("[\\t ]+", " ")
                .replaceAll("\\R{3,}", "\n\n")
                .trim();
    }
}
