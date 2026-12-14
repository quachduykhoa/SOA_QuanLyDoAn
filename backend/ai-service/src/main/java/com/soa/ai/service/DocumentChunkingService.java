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

    private final DocumentParser documentParser = new ApacheTikaDocumentParser();
    private final DocumentSplitter documentSplitter = DocumentSplitters.recursive(CHUNK_SIZE_CHARS, CHUNK_OVERLAP_CHARS);

    /**
     * Parses raw document bytes (PDF, DOCX, TXT...) using LangChain4j Apache Tika
     * and splits the extracted text into overlapping semantic chunks.
     */
    public List<TextSegment> parseAndSplit(byte[] fileBytes, String fileName) {
        if (fileBytes == null || fileBytes.length == 0) {
            return List.of();
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(fileBytes)) {
            Document doc = documentParser.parse(in);
            if (doc == null || doc.text() == null || doc.text().isBlank()) {
                return List.of();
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
