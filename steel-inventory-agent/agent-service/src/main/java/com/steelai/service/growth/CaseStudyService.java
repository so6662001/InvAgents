package com.steelai.service.growth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.domain.entity.CaseStudy;
import com.steelai.domain.mapper.CaseStudyMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CaseStudyService {

    private final CaseStudyMapper caseMapper;

    public List<CaseStudy> listPublished(String industry, String scale) {
        LambdaQueryWrapper<CaseStudy> q = new LambdaQueryWrapper<CaseStudy>()
                .eq(CaseStudy::getStatus, "PUBLISHED")
                .orderByDesc(CaseStudy::getPublishTime);
        if (industry != null) q.eq(CaseStudy::getIndustry, industry);
        if (scale != null) q.eq(CaseStudy::getScale, scale);
        return caseMapper.selectList(q);
    }

    public List<CaseStudy> listForReview() {
        return caseMapper.selectList(
                new LambdaQueryWrapper<CaseStudy>()
                        .eq(CaseStudy::getStatus, "PENDING_REVIEW")
                        .orderByDesc(CaseStudy::getCreateTime));
    }

    public List<CaseStudy> listAll() {
        return caseMapper.selectList(
                new LambdaQueryWrapper<CaseStudy>().orderByDesc(CaseStudy::getCreateTime));
    }

    public void create(CaseStudy cs) {
        cs.setStatus("DRAFT");
        cs.setViewCount(0);
        cs.setShareCount(0);
        cs.setCreateTime(LocalDateTime.now());
        caseMapper.insert(cs);
    }

    public void submitForReview(Long id) {
        CaseStudy cs = caseMapper.selectById(id);
        if (cs != null) { cs.setStatus("PENDING_REVIEW"); caseMapper.updateById(cs); }
    }

    public void approve(Long id, String reviewer) {
        CaseStudy cs = caseMapper.selectById(id);
        if (cs != null && "PENDING_REVIEW".equals(cs.getStatus())) {
            cs.setStatus("PUBLISHED");
            cs.setReviewer(reviewer);
            cs.setReviewTime(LocalDateTime.now());
            cs.setPublishTime(LocalDateTime.now());
            caseMapper.updateById(cs);
        }
    }

    public void reject(Long id, String reviewer) {
        CaseStudy cs = caseMapper.selectById(id);
        if (cs != null) {
            cs.setStatus("REJECTED");
            cs.setReviewer(reviewer);
            cs.setReviewTime(LocalDateTime.now());
            caseMapper.updateById(cs);
        }
    }

    public void incrementView(Long id) {
        CaseStudy cs = caseMapper.selectById(id);
        if (cs != null) { cs.setViewCount(cs.getViewCount() + 1); caseMapper.updateById(cs); }
    }

    public List<CaseStudy> recommend(String industry, String scale, String highlightTag) {
        LambdaQueryWrapper<CaseStudy> q = new LambdaQueryWrapper<CaseStudy>()
                .eq(CaseStudy::getStatus, "PUBLISHED");
        if (industry != null) q.eq(CaseStudy::getIndustry, industry);
        if (scale != null) q.eq(CaseStudy::getScale, scale);
        if (highlightTag != null) q.like(CaseStudy::getHighlightTags, highlightTag);
        q.orderByDesc(CaseStudy::getViewCount).last("LIMIT 5");
        return caseMapper.selectList(q);
    }
}
