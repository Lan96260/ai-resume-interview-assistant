package com.example.ai_interview.interview;

/** 下一题出参：可能是追问，也可能是新主问题；finished=true 时面试结束。 */
public class NextQuestionVO {

    private InterviewQuestionVO question;
    private boolean finished;
    private String message;

    public NextQuestionVO() {
    }

    public NextQuestionVO(InterviewQuestionVO question, boolean finished, String message) {
        this.question = question;
        this.finished = finished;
        this.message = message;
    }

    public InterviewQuestionVO getQuestion() {
        return question;
    }

    public void setQuestion(InterviewQuestionVO question) {
        this.question = question;
    }

    public boolean isFinished() {
        return finished;
    }

    public void setFinished(boolean finished) {
        this.finished = finished;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}