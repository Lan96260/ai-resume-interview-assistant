package com.example.ai_interview.resume;

import java.util.List;

/**
 * LLM-1 抽取结果：经历事件 VO（接口返回结构）。
 */
public class ExtractEventVO {

    private Long id;
    private Integer seq;
    private String section;
    private String title;
    private StarVO star;
    private String evidenceRef;
    private List<String> missingFields;

    public ExtractEventVO() {
    }

    public ExtractEventVO(Long id, Integer seq, String section, String title,
                          StarVO star, String evidenceRef, List<String> missingFields) {
        this.id = id;
        this.seq = seq;
        this.section = section;
        this.title = title;
        this.star = star;
        this.evidenceRef = evidenceRef;
        this.missingFields = missingFields;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getSeq() {
        return seq;
    }

    public void setSeq(Integer seq) {
        this.seq = seq;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public StarVO getStar() {
        return star;
    }

    public void setStar(StarVO star) {
        this.star = star;
    }

    public String getEvidenceRef() {
        return evidenceRef;
    }

    public void setEvidenceRef(String evidenceRef) {
        this.evidenceRef = evidenceRef;
    }

    public List<String> getMissingFields() {
        return missingFields;
    }

    public void setMissingFields(List<String> missingFields) {
        this.missingFields = missingFields;
    }
}