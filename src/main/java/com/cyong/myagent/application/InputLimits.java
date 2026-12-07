package com.cyong.myagent.application;
public final class InputLimits {
    private InputLimits() { }
    public static void text(String value, String field, int maximum) {
        if (value == null || value.isBlank() || value.length() > maximum)
            throw new IllegalArgumentException(field + " 不能为空且不能超过 " + maximum + " 字符");
    }
}
