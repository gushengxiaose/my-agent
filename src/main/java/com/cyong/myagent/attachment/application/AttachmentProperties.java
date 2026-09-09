package com.cyong.myagent.attachment.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

@Component
@ConfigurationProperties(prefix = "my-agent.attachments")
public class AttachmentProperties {

    private DataSize maxFileSize = DataSize.ofMegabytes(10);
    private int maxExtractedCharacters = 60_000;
    private int maxImportedQuestions = 30;
    private int recommendationLimit = 10;
    private String visionModel = "qwen-vl-plus";

    public DataSize getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(DataSize maxFileSize) {
        this.maxFileSize = maxFileSize;
    }

    public int getMaxExtractedCharacters() {
        return maxExtractedCharacters;
    }

    public void setMaxExtractedCharacters(int maxExtractedCharacters) {
        this.maxExtractedCharacters = maxExtractedCharacters;
    }

    public int getMaxImportedQuestions() {
        return maxImportedQuestions;
    }

    public void setMaxImportedQuestions(int maxImportedQuestions) {
        this.maxImportedQuestions = maxImportedQuestions;
    }

    public int getRecommendationLimit() {
        return recommendationLimit;
    }

    public void setRecommendationLimit(int recommendationLimit) {
        this.recommendationLimit = recommendationLimit;
    }

    public String getVisionModel() {
        return visionModel;
    }

    public void setVisionModel(String visionModel) {
        this.visionModel = visionModel;
    }
}
