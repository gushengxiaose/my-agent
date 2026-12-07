package com.cyong.myagent.application;
import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.ai.document.Document;
public interface KnowledgeDocumentFactory { Document toDocument(InterviewQuestion question); }
