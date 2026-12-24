package com.soa.ai.service;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.parser.apache.tika.ApacheTikaDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.util.List;

@Service
public class DocumentChunkingService {

    private static final Logger log = LoggerFactory.getLogger(DocumentChunkingService.class);
    private static final int CHUNK_SIZE_CHARS = 500;
    private static final int CHUNK_OVERLAP_CHARS = 100;
    private static final int MAX_CHUNKS_PER_DOC = 30;
    private static final int MAX_PARSE_BYTES = 15 * 1024 * 1024;
    private static final int MAX_EXTRACTED_CHARS = 100_000;

    private final DocumentParser documentParser = new ApacheTikaDocumentParser();
    private final DocumentSplitter documentSplitter = DocumentSplitters.recursive(CHUNK_SIZE_CHARS, CHUNK_OVERLAP_CHARS);

    public List<TextSegment> parseAndSplit(byte[] fileBytes, String fileName) {
        if (fileBytes == null || fileBytes.length == 0 || fileBytes.length > MAX_PARSE_BYTES) {
            if (fileBytes != null && fileBytes.length > MAX_PARSE_BYTES) {
                log.warn("Bỏ qua trích xuất file '{}' vì vượt giới hạn 15MB chống Zip-Bomb ({} bytes)", fileName, fileBytes.length);
            }
            return List.of();
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(fileBytes)) {
            Document doc = documentParser.parse(in);
            if (doc == null || doc.text() == null || doc.text().isBlank()) {
                return List.of();
            }
            String text = doc.text();
            if (text.length() > MAX_EXTRACTED_CHARS) {
                doc = Document.from(text.substring(0, MAX_EXTRACTED_CHARS));
            }
            List<TextSegment> segments = documentSplitter.split(doc);
            if (segments.size() > MAX_CHUNKS_PER_DOC) {
                return segments.subList(0, MAX_CHUNKS_PER_DOC);
            }
            return segments;
        } catch (Exception e) {
            log.warn("Không thể trích xuất nội dung file '{}' để tách chunk: {}", fileName, e.getMessage());
            return List.of();
        }
    }
}
