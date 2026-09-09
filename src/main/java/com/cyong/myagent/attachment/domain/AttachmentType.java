package com.cyong.myagent.attachment.domain;

public enum AttachmentType {
    JOB_POSTING("职位描述"),
    RESUME("个人简历"),
    INTERVIEW_KNOWLEDGE("面试知识资料"),
    UNKNOWN("未明确分类的资料");

    private final String displayName;

    AttachmentType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
