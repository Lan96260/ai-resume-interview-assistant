package com.example.ai_interview.interview;

import java.util.List;

/** 单场面试详情：题目 + 回答 + 分数。 */
public class SessionDetailVO {

    private InterviewSession session;
    private List<Item> items;

    public SessionDetailVO() {
    }

    public SessionDetailVO(InterviewSession session, List<Item> items) {
        this.session = session;
        this.items = items;
    }

    public InterviewSession getSession() {
        return session;
    }

    public void setSession(InterviewSession session) {
        this.session = session;
    }

    public List<Item> getItems() {
        return items;
    }

    public void setItems(List<Item> items) {
        this.items = items;
    }

    public static class Item {

        private InterviewQuestionVO question;
        private InterviewAnswer answer;

        public Item() {
        }

        public Item(InterviewQuestionVO question, InterviewAnswer answer) {
            this.question = question;
            this.answer = answer;
        }

        public InterviewQuestionVO getQuestion() {
            return question;
        }

        public void setQuestion(InterviewQuestionVO question) {
            this.question = question;
        }

        public InterviewAnswer getAnswer() {
            return answer;
        }

        public void setAnswer(InterviewAnswer answer) {
            this.answer = answer;
        }
    }
}