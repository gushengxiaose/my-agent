package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnswerFormatValidatorTest {

    private final AnswerFormatValidator validator = new AnswerFormatValidator();

    @Test
    void shouldAcceptAnswerWithRequiredSections() {
        String answer = """
                1. 核心结论
                HashMap 底层是数组、链表和红黑树。

                2. 原理解释
                JDK 1.8 中，当链表过长时会转成红黑树。

                3. 面试回答版本
                面试中可以这样回答：HashMap 底层采用数组加链表加红黑树。

                4. 常见追问
                为什么链表会转红黑树？
                """;

        assertTrue(validator.isValid(answer));
    }

    @Test
    void shouldRejectBlankAnswer() {
        assertFalse(validator.isValid(""));
        assertFalse(validator.isValid("   "));
        assertFalse(validator.isValid(null));
    }

    @Test
    void shouldRejectAnswerWithoutRequiredSections() {
        String answer = "HashMap 底层是数组、链表和红黑树。";

        assertFalse(validator.isValid(answer));
    }
}