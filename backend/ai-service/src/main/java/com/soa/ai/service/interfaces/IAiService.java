package com.soa.ai.service.interfaces;

import com.soa.ai.dto.AiDTOs.*;
import java.util.List;

public interface IAiService {
    List<SemanticSearchItem> semanticSearch(SemanticSearchRequest req, String authRole, String authMaDinhDanh);
    int reindexAll(String authRole, String authMaDinhDanh);
    TomTatChatResponse summarizeUnreadChat(String maDeTai, String authRole, String authMaDinhDanh);
}
