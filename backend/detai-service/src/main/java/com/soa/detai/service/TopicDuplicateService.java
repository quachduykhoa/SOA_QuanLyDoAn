package com.soa.detai.service;

import com.soa.common.util.TextNormalizer;
import com.soa.detai.dto.DeTaiDTOs.DuplicateCheckResult;
import com.soa.detai.dto.DeTaiDTOs.DuplicateMatchDTO;
import com.soa.detai.entity.DeTai;
import com.soa.detai.repository.DeTaiRepository;
import org.apache.commons.text.similarity.CosineSimilarity;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class TopicDuplicateService {

    private static final CosineSimilarity COSINE = new CosineSimilarity();
    private static final Set<String> IGNORED_STATUSES = Set.of("DA_HUY", "TU_CHOI");
    private static final Set<String> STOP_WORDS = Set.of(
            "nghien", "cuu", "xay", "dung", "ung", "phat", "trien", "he", "thong",
            "quan", "ly", "tai", "truong", "dai", "hoc", "quy", "nhon", "cua", "cho", "va",
            "cac", "tren", "mot", "so", "bang", "theo", "mo", "hinh", "giai", "phap", "de",
            "nckh", "sinh", "vien", "giang", "co", "nham", "nang", "cao", "hieu", "qua", "trong"
    );

    private final DeTaiRepository deTaiRepository;

    public TopicDuplicateService(DeTaiRepository deTaiRepository) {
        this.deTaiRepository = deTaiRepository;
    }

    public DuplicateCheckResult checkDuplicate(String tenDeTai, String moTa, String excludeMaDeTai) {
        if (tenDeTai == null || tenDeTai.isBlank()) {
            return new DuplicateCheckResult("AN_TOAN", false, 0.0, "Chưa nhập tên đề tài để kiểm tra.", List.of());
        }

        String normTitle = normalize(tenDeTai);
        Map<CharSequence, Integer> titleVec = toFrequencyMap(normTitle);
        Map<CharSequence, Integer> descVec = toFrequencyMap(normalize(moTa));

        List<DuplicateMatchDTO> matches = deTaiRepository.findAll().stream()
                .filter(dt -> !IGNORED_STATUSES.contains(dt.getTrangThai()))
                .filter(dt -> excludeMaDeTai == null || !excludeMaDeTai.equalsIgnoreCase(dt.getMaDeTai()))
                .map(dt -> {
                    double score = computeScore(normTitle, titleVec, descVec, dt);
                    return new DuplicateMatchDTO(dt.getMaDeTai(), dt.getTenDeTai(), dt.getMaDot(),
                            dt.getMaKhoa(), dt.getTrangThai(), Math.round(score * 10.0) / 10.0);
                })
                .filter(m -> m.getTyLeTrung() >= 35.0)
                .sorted(Comparator.comparingDouble(DuplicateMatchDTO::getTyLeTrung).reversed())
                .limit(5)
                .toList();

        return phanLoaiKetQua(matches);
    }

    private DuplicateCheckResult phanLoaiKetQua(List<DuplicateMatchDTO> matches) {
        double max = matches.isEmpty() ? 0.0 : matches.get(0).getTyLeTrung();
        if (max >= 85.0) {
            DuplicateMatchDTO top = matches.get(0);
            String msg = "Trùng lặp rất cao (" + max + "%) với đề tài " + top.getMaDeTai()
                    + " (Đợt " + (top.getMaDot() != null ? top.getMaDot() : "trước") + "). Vui lòng đổi hướng nghiên cứu hoặc nêu rõ điểm mới.";
            return new DuplicateCheckResult("TRUNG_LAP_CAO", true, max, msg, matches);
        }
        if (max >= 50.0) {
            return new DuplicateCheckResult("CANH_BAO_KE_THUA", false, max,
                    "Có đề tài tương tự các năm trước (" + max + "%). Hội đồng sẽ đối chiếu tính mới/kế thừa khi xét duyệt.", matches);
        }
        return new DuplicateCheckResult("AN_TOAN", false, max,
                "Không phát hiện trùng lặp đáng kể với kho đề tài các năm trước.", matches);
    }

    private double computeScore(String normTitle, Map<CharSequence, Integer> titleVec,
                                Map<CharSequence, Integer> descVec, DeTai candidate) {
        String candTitle = normalize(candidate.getTenDeTai());
        if (!normTitle.isEmpty() && normTitle.equals(candTitle)) {
            return 100.0;
        }
        double titleSim = cosine(titleVec, toFrequencyMap(candTitle));
        Map<CharSequence, Integer> candDescVec = toFrequencyMap(normalize(candidate.getMoTa()));
        if (descVec.isEmpty() || candDescVec.isEmpty()) {
            return titleSim * 100.0;
        }
        return Math.max(titleSim, 0.75 * titleSim + 0.25 * cosine(descVec, candDescVec)) * 100.0;
    }

    private double cosine(Map<CharSequence, Integer> a, Map<CharSequence, Integer> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Double sim = COSINE.cosineSimilarity(a, b);
        return sim != null && !sim.isNaN() ? sim : 0.0;
    }

    private Map<CharSequence, Integer> toFrequencyMap(String normalized) {
        if (normalized.isEmpty()) return Map.of();
        List<String> words = Arrays.stream(normalized.split("\\s+"))
                .filter(w -> w.length() >= 2 && !STOP_WORDS.contains(w))
                .toList();
        if (words.isEmpty()) return Map.of();

        Map<CharSequence, Integer> freq = new HashMap<>();
        for (int i = 0; i < words.size(); i++) {
            freq.merge(words.get(i), 1, Integer::sum);
            if (i + 1 < words.size()) {
                freq.merge(words.get(i) + "_" + words.get(i + 1), 1, Integer::sum);
            }
        }
        return freq;
    }

    private String normalize(String input) {
        if (input == null || input.isBlank()) return "";
        return TextNormalizer.normalizeVietnamese(input)
                .replaceAll("[^a-z0-9\\s]", " ")
                .trim();
    }
}
