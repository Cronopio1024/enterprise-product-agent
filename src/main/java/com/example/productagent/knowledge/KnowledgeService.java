package com.example.productagent.knowledge;

import com.example.productagent.api.dto.SourceResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class KnowledgeService {

    private static final List<String> DOCUMENTS = List.of(
            "knowledge/product-overview.md",
            "knowledge/faq.md",
            "knowledge/security-and-support.md");
    private static final Pattern LATIN_WORDS = Pattern.compile("[a-z0-9][a-z0-9_-]*");
    private static final Pattern HAN_SEQUENCE = Pattern.compile("\\p{IsHan}+");
    private static final int TOP_K = 3;
    private static final double MIN_RELEVANT_SCORE = 2.0;

    private final List<IndexedChunk> indexedChunks;

    public KnowledgeService() {
        this.indexedChunks = loadAndIndexDocuments();
    }

    public RetrievalResult retrieve(String question, int limit) {
        if (question == null || question.isBlank()) {
            return RetrievalResult.empty();
        }

        Set<String> queryTokens = tokenize(question);
        String normalizedQuestion = normalize(question);
        int safeLimit = Math.max(1, Math.min(limit, TOP_K));

        List<ScoredChunk> scored = indexedChunks.stream()
                .map(indexed -> new ScoredChunk(indexed.chunk(), score(
                        queryTokens,
                        normalizedQuestion,
                        indexed)))
                .filter(item -> item.score() >= MIN_RELEVANT_SCORE)
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(safeLimit)
                .toList();

        if (scored.isEmpty()) {
            return RetrievalResult.empty();
        }

        List<KnowledgeChunk> chunks = scored.stream()
                .map(ScoredChunk::chunk)
                .toList();
        List<SourceResponse> sources = chunks.stream()
                .map(chunk -> new SourceResponse(
                        chunk.documentId(),
                        chunk.title(),
                        chunk.section()))
                .toList();
        return new RetrievalResult(chunks, sources);
    }

    private double score(
            Set<String> queryTokens,
            String normalizedQuestion,
            IndexedChunk indexed) {
        double score = 0;
        for (String token : queryTokens) {
            if (indexed.headingTokens().contains(token)) {
                score += 5;
            }
            score += Math.min(indexed.bodyTokenCounts().getOrDefault(token, 0), 3);
        }

        String normalizedHeading = normalize(indexed.heading());
        if (!normalizedQuestion.isBlank()
                && normalizedHeading.contains(normalizedQuestion)) {
            score += 8;
        }

        String normalizedContent = indexed.normalizedSearchable();
        if (normalizedQuestion.length() >= 3
                && normalizedContent.contains(normalizedQuestion)) {
            score += 5;
        }
        return score;
    }

    private List<IndexedChunk> loadAndIndexDocuments() {
        List<IndexedChunk> chunks = new ArrayList<>();
        for (String documentPath : DOCUMENTS) {
            String markdown = readDocument(documentPath);
            String documentId = documentPath.substring(
                    documentPath.lastIndexOf('/') + 1,
                    documentPath.lastIndexOf('.'));
            String documentTitle = extractDocumentTitle(markdown, documentId);

            String[] sections = markdown.split("(?m)^##\\s+");
            for (int i = 1; i < sections.length; i++) {
                String sectionBlock = sections[i].trim();
                int lineBreak = sectionBlock.indexOf('\n');
                String heading = lineBreak < 0
                        ? sectionBlock
                        : sectionBlock.substring(0, lineBreak).trim();
                String content = lineBreak < 0
                        ? ""
                        : sectionBlock.substring(lineBreak + 1).trim();
                KnowledgeChunk chunk = new KnowledgeChunk(
                        documentId,
                        documentTitle,
                        heading,
                        content);
                String searchable = documentTitle + "\n" + heading + "\n" + content;
                Map<String, Integer> tokenCounts = countTokens(searchable);
                chunks.add(new IndexedChunk(
                        chunk,
                        heading,
                        tokenize(heading),
                        tokenCounts,
                        normalize(searchable)));
            }
        }
        return List.copyOf(chunks);
    }

    private String readDocument(String path) {
        try {
            return new ClassPathResource(path)
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("无法加载知识文档: " + path, exception);
        }
    }

    private String extractDocumentTitle(String markdown, String fallback) {
        for (String line : markdown.split("\\R")) {
            if (line.startsWith("# ")) {
                return line.substring(2).trim();
            }
        }
        return fallback;
    }

    private Set<String> tokenize(String text) {
        String normalized = normalize(text);
        Set<String> tokens = new LinkedHashSet<>();

        Matcher latinMatcher = LATIN_WORDS.matcher(normalized);
        while (latinMatcher.find()) {
            tokens.add(latinMatcher.group());
        }

        Matcher hanMatcher = HAN_SEQUENCE.matcher(normalized);
        while (hanMatcher.find()) {
            String sequence = hanMatcher.group();
            if (sequence.length() <= 6) {
                tokens.add(sequence);
            }
            for (int i = 0; i + 1 < sequence.length(); i++) {
                tokens.add(sequence.substring(i, i + 2));
            }
        }
        return tokens;
    }

    private Map<String, Integer> countTokens(String text) {
        Map<String, Integer> counts = new HashMap<>();
        for (String token : tokenize(text)) {
            int occurrences = countOccurrences(normalize(text), token);
            counts.put(token, occurrences);
        }
        return counts;
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += Math.max(token.length(), 1);
        }
        return count;
    }

    private String normalize(String text) {
        return text == null
                ? ""
                : text.toLowerCase(Locale.ROOT)
                        .replaceAll("\\s+", "")
                        .replaceAll("[，。！？、；：“”‘’,.!?;:()【】]", "");
    }

    private record IndexedChunk(
            KnowledgeChunk chunk,
            String heading,
            Set<String> headingTokens,
            Map<String, Integer> bodyTokenCounts,
            String normalizedSearchable
    ) {
    }

    private record ScoredChunk(KnowledgeChunk chunk, double score) {
    }
}
