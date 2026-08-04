package com.cyong.myagent.domain;

import java.util.List;

public record InterviewQuestion(long id,
                                String title,
                                String category,
                                String difficult,
                                List<String> tags,
                                List<String> keywords,
                                String shortAnswer,
                                String detailedAnswer){
    public InterviewQuestion{
        tags = tags == null ? List.of() : List.copyOf(tags);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }

}
