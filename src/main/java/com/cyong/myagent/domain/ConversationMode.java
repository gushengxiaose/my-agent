package com.cyong.myagent.domain;

public enum ConversationMode {
    GENERAL("general"),
    INTERVIEW("interview");

    private final String value;

    ConversationMode(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static ConversationMode fromValue(String value) {
        for (ConversationMode mode : values()) {
            if (mode.value.equalsIgnoreCase(value)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("不支持的会话模式: " + value);
    }
}
