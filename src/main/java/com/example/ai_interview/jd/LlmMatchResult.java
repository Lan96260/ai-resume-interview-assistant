package com.example.ai_interview.jd;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * LLM 匹配模型输出（Jackson 反序列化目标，与 match_v1 提示词契约一致）。
 */
public class LlmMatchResult {

    @NotNull(message = "capabilities 不能缺失")
    @Valid
    private List<Capability> capabilities;

    public List<Capability> getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(List<Capability> capabilities) {
        this.capabilities = capabilities;
    }

    public static class Capability {

        @NotEmpty(message = "name 不能为空")
        private String name;
        @NotNull(message = "weight 不能缺失")
        private Double weight;
        @NotEmpty(message = "status 不能为空")
        private String status;
        private Long evidenceEventId;
        private String suggestion;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public Double getWeight() {
            return weight;
        }

        public void setWeight(Double weight) {
            this.weight = weight;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Long getEvidenceEventId() {
            return evidenceEventId;
        }

        public void setEvidenceEventId(Long evidenceEventId) {
            this.evidenceEventId = evidenceEventId;
        }

        public String getSuggestion() {
            return suggestion;
        }

        public void setSuggestion(String suggestion) {
            this.suggestion = suggestion;
        }
    }
}