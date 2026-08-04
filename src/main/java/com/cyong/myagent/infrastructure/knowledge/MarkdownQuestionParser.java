package com.cyong.myagent.infrastructure.knowledge;

import com.cyong.myagent.domain.InterviewQuestion;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MarkdownQuestionParser {
    private static final Pattern QUESTION_HEADER =
            Pattern.compile("^##\\s+(\\d+)\\.\\s*(.+)$");

    private MarkdownQuestionParser() {}

    public static List<InterviewQuestion> parse(String markdown) {
        List<InterviewQuestion> questions = new ArrayList<>();
        QuestionBuilder current = null;
        Section section = Section.NONE;

        String[] lines = markdown.split("\\R", -1);

        for(String rawLine : lines) {
            String line = rawLine.trim();
            if(line.startsWith("##") && !line.startsWith("###")) {
                if(current != null) {
                    questions.add(current.build());
                }

                Matcher matcher = QUESTION_HEADER.matcher(line);
                if(!matcher.matches()){
                    throw new IllegalArgumentException("无法解析题目标题: " + line);
                }
                long id = Long.parseLong(matcher.group(1));
                String title = matcher.group(2).trim();

                current = new QuestionBuilder(id, title);
                section = Section.NONE;
                continue;
            }
            if(current == null) {
                continue;
            }
            if(line.equals("---")) {
                questions.add(current.build());
                current = null;
                section = Section.NONE;
                continue;
            }
            if(line.startsWith("### 简短回答")) {
                section = Section.SHORT_ANSWER;
                continue;
            }
            if(line.startsWith("### 详细回答")) {
                section = Section.DETAILED_ANSWER;
                continue;
            }
            if(section == Section.NONE) {
                parseMetadata(current, line);
                continue;
            }
            current.append(section, rawLine);
        }
        if(current != null) {
            questions.add(current.build());
        }
        return List.copyOf(questions);
    }
    private static void parseMetadata(QuestionBuilder builder, String line) {
       int separatorIndex = line.indexOf('：');
       if(separatorIndex < 0) {
           separatorIndex = line.indexOf(':');
           return;
       }
       String key = line.substring(0, separatorIndex).trim();
       String value = line.substring(separatorIndex + 1).trim();
        switch (key) {
            case "分类" -> builder.category = value;
            case "难度" -> builder.difficulty = value;
            case "标签" -> builder.tags = splitList(value);
            case "关键词" -> builder.keywords = splitList(value);
            default -> {
                // 暂时忽略未知字段
            }
        }
    }
    private static List<String> splitList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }

        return Arrays.stream(value.split("[,，]"))
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .toList();
    }

    private enum Section {
        NONE,
        SHORT_ANSWER,
        DETAILED_ANSWER
    }

    private static class QuestionBuilder {

        private final long id;
        private final String title;

        private String category = "";
        private String difficulty = "";
        private List<String> tags = List.of();
        private List<String> keywords = List.of();

        private final StringBuilder shortAnswer = new StringBuilder();
        private final StringBuilder detailedAnswer = new StringBuilder();

        private QuestionBuilder(long id, String title) {
            this.id = id;
            this.title = title;
        }

        private void append(Section section, String rawLine) {
            String line = rawLine.trim();

            if (line.isBlank()) {
                return;
            }

            StringBuilder target = section == Section.SHORT_ANSWER
                    ? shortAnswer
                    : detailedAnswer;

            if (!target.isEmpty()) {
                target.append('\n');
            }

            target.append(line);
        }

        private InterviewQuestion build() {
            return new InterviewQuestion(
                    id,
                    title,
                    category,
                    difficulty,
                    tags,
                    keywords,
                    shortAnswer.toString().trim(),
                    detailedAnswer.toString().trim()
            );
        }
    }
}
