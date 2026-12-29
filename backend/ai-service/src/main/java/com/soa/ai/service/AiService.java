package com.soa.ai.service;

import com.soa.ai.client.ChatClient;
import com.soa.ai.client.DeTaiClient;
import com.soa.ai.client.StorageClient;
import com.soa.ai.dto.AiDTOs.*;
import com.soa.ai.entity.TomTatChat;
import com.soa.ai.helper.AiHelper;
import com.soa.ai.repository.TomTatChatRepository;
import com.soa.ai.repository.VectorIndexRepository;
import dev.langchain4j.data.segment.TextSegment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AiService {

    private final TomTatChatRepository tomTatChatRepository;
    private final VectorEmbeddingService embeddingService;
    private final ChatSummaryService chatSummaryService;
    private final ChatClient chatClient;
    private final AiHelper aiHelper;

    @Autowired
    public AiService(TomTatChatRepository tomTatChatRepository,
                     VectorEmbeddingService embeddingService,
                     ChatSummaryService chatSummaryService,
                     ChatClient chatClient,
                     AiHelper aiHelper) {
        this.tomTatChatRepository = tomTatChatRepository;
        this.embeddingService = embeddingService;
        this.chatSummaryService = chatSummaryService;
        this.chatClient = chatClient;
        this.aiHelper = aiHelper;
    }

    public AiService(VectorIndexRepository vectorIndexRepository,
                     TomTatChatRepository tomTatChatRepository,
                     VectorEmbeddingService embeddingService,
                     ChatSummaryService chatSummaryService,
                     DeTaiClient deTaiClient,
                     StorageClient storageClient,
                     ChatClient chatClient) {
        this(tomTatChatRepository, embeddingService, chatSummaryService, chatClient,
                new AiHelper(vectorIndexRepository, embeddingService, deTaiClient, storageClient));
    }

    List<TextSegment> tachNoiDungTaiLieu(byte[] fileBytes, String fileName) {
        return aiHelper.tachNoiDungTaiLieu(fileBytes, fileName);
    }

    public int reindexAll(String role, String maUser) {
        aiHelper.requireAdmin(role);
        int dim = embeddingService.getEmbeddingDim();
        Map<String, DeTaiClientDTO> topicMap = aiHelper.fetchTopicMap();
        topicMap.values().forEach(dt -> aiHelper.upsertVector(
                "DETAI", dt.maDeTai(), dt.maDeTai(), dt.tenDeTai(), aiHelper.buildTopicText(dt), dim));
        return topicMap.size() + aiHelper.danhChiMucTaiLieu(topicMap, role, maUser, dim);
    }

    public List<SemanticSearchItem> semanticSearch(SemanticSearchRequest req, String role, String maUser) {
        aiHelper.validateSearchRequest(req, maUser);
        double[] queryVec = embeddingService.embedText(req.query());
        return aiHelper.rankSearchResults(req, queryVec, aiHelper.fetchTopicMap(), role, maUser);
    }

    public TomTatChatResponse summarizeUnreadChat(String maDeTai, String role, String maUser) {
        aiHelper.requireLoggedIn(maUser, "AI tóm tắt tin nhắn");
        List<TinNhanClientDTO> unread = aiHelper.fetchUnreadMessages(chatClient, maDeTai, role, maUser);
        if (unread.isEmpty()) return aiHelper.emptySummaryResponse(maDeTai);

        Long maxId = unread.get(unread.size() - 1).id();
        return tomTatChatRepository
                .findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc(maDeTai, maUser, maxId)
                .map(aiHelper::toCachedSummaryResponse)
                .orElseGet(() -> luuTomTatChat(maDeTai, maUser, maxId, unread));
    }

    private TomTatChatResponse luuTomTatChat(String maDeTai, String maUser,
                                                    Long maxId, List<TinNhanClientDTO> unread) {
        ChatSummaryService.SummaryResult res = chatSummaryService.summarize(maDeTai, unread);
        TomTatChat saved = tomTatChatRepository.save(
                aiHelper.buildSummaryEntity(maDeTai, maUser, maxId, unread.size(), res));
        return new TomTatChatResponse(
                maDeTai, unread.size(), maxId, res.text(), res.source(), saved.getNgayTao());
    }
}
