package com.cyong.myagent.infrastructure.knowledge;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.application.KnowledgeReviewStatus;
import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeEntity;
import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeJpaRepository;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public class MarkdownQuestionRepository implements QuestionRepository {
    private final List<InterviewQuestion> questions;
    private final java.util.Map<String, InterviewQuestion> questionsById;
    private final GeneratedKnowledgeJpaRepository generatedKnowledgeRepository;

    public MarkdownQuestionRepository(GeneratedKnowledgeJpaRepository generatedKnowledgeRepository) {
        this.generatedKnowledgeRepository = generatedKnowledgeRepository;
        this.questions = loadQuestions();
        this.questionsById = questions.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(InterviewQuestion::id, q -> q));
    }
    @Override
    public List<InterviewQuestion> findAll() {
        return Stream.concat(
                        questions.stream(),
                        generatedKnowledgeRepository.findAllByStatusOrderByCreatedAtAsc(KnowledgeReviewStatus.APPROVED).stream()
                                .map(GeneratedKnowledgeEntity::toDomain)
                )
                .toList();
    }

    @Override
    public java.util.Optional<InterviewQuestion> findById(String id) {
        if (id == null || id.isBlank()) return java.util.Optional.empty();
        var local = questionsById.get(id);
        if (local != null) return java.util.Optional.of(local);
        return generatedKnowledgeRepository.findById(id)
                .filter(entity -> entity.getStatus() == KnowledgeReviewStatus.APPROVED)
                .map(GeneratedKnowledgeEntity::toDomain);
    }

    private List<InterviewQuestion> loadQuestions() {
        try{
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:/knowledge/*.md");
            if (resources.length == 0) {
                throw new IllegalStateException("题库目录不存在或没有 Markdown 文件：knowledge/");
            }

            List<InterviewQuestion> result = new ArrayList<>();
            Set<String> knowledgeIds = new HashSet<>();
            for (Resource resource : resources) {
                String sourceFile = resource.getFilename();
                if (sourceFile == null) {
                    throw new IllegalStateException("无法识别题库文件名：" + resource);
                }
                String markdown;
                try (var input = resource.getInputStream()) {
                    markdown = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
                List<InterviewQuestion> fileQuestions = MarkdownQuestionParser.parse(sourceFile, markdown);
                for (InterviewQuestion question : fileQuestions) {
                    if (!knowledgeIds.add(question.id())) {
                        throw new IllegalStateException("知识库 ID 重复：" + question.id());
                    }
                }
                result.addAll(fileQuestions);
            }

            result.sort(Comparator.comparing(InterviewQuestion::sourceFile)
                    .thenComparingInt(InterviewQuestion::displayOrder));
            if(result.isEmpty()) {
                throw new IllegalStateException("题库文件中没有题目");
            }
            return result;
        }catch (Exception e) {
            throw new IllegalStateException("无法读取题库文件", e);
        }
    }
}
