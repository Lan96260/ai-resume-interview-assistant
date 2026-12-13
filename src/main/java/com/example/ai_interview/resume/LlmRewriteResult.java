package com.example.ai_interview.resume;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * LLM-2 改写模型输出（Jackson 反序列化目标，字段名与 rewrite_v1 提示词契约一致）。
 */
public class LlmRewriteResult {

    @NotNull(message = "suggestions 不能缺失")
    @Valid
    private List<Suggestion> suggestions;

    public List<Suggestion> getSuggestions() {
        return suggestions;
    }

    public void setSuggestions(List<Suggestion> suggestions) {
        this.suggestions = suggestions;
    }

    public static class Suggestion {

        @NotNull(message = "eventIds 不能缺失")
        private List<Integer> eventIds;
        @NotNull(message = "type 不能缺失")
        @Pattern(regexp = "rewrite|missing", message = "type 只能是 rewrite|missing")
        private String type;
        private String original;
        private String suggested;
        private String reason;
        private String missingField;
        private String hint;

        public List<Integer> getEventIds() {
            return eventIds;
        }

        public void setEventIds(List<Integer> eventIds) {
            this.eventIds = eventIds;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getOriginal() {
            return original;
        }

        public void setOriginal(String original) {
            this.original = original;
        }

        public String getSuggested() {
            return suggested;
        }

        public void setSuggested(String suggested) {
            this.suggested = suggested;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public String getMissingField() {
            return missingField;
        }

        public void setMissingField(String missingField) {
            this.missingField = missingField;
        }

        public String getHint() {
            return hint;
        }

        public void setHint(String hint) {
            this.hint = hint;
        }
    }
}