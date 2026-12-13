package com.example.ai_interview.resume;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * LLM-1 抽取模型输出（Jackson 反序列化目标，字段名与提示词 JSON 契约一致）。
 */
public class LlmExtractResult {

    @NotNull(message = "events 不能缺失")
    @Valid
    private List<Event> events;

    public List<Event> getEvents() {
        return events;
    }

    public void setEvents(List<Event> events) {
        this.events = events;
    }

    public static class Event {

        @NotNull(message = "section 不能缺失")
        private String section;
        private String title;
        @NotNull(message = "star 不能缺失")
        @Valid
        private Star star;
        @NotNull(message = "evidenceRef 不能缺失")
        private String evidenceRef;
        private List<String> missingFields;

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

        public Star getStar() {
            return star;
        }

        public void setStar(Star star) {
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

    public static class Star {

        private String situation;
        private String task;
        private String action;
        private String result;

        public String getSituation() {
            return situation;
        }

        public void setSituation(String situation) {
            this.situation = situation;
        }

        public String getTask() {
            return task;
        }

        public void setTask(String task) {
            this.task = task;
        }

        public String getAction() {
            return action;
        }

        public void setAction(String action) {
            this.action = action;
        }

        public String getResult() {
            return result;
        }

        public void setResult(String result) {
            this.result = result;
        }
    }
}