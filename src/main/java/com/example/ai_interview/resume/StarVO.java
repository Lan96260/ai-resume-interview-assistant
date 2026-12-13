package com.example.ai_interview.resume;

/**
 * STAR 四要素 VO。
 */
public class StarVO {

    private String situation;
    private String task;
    private String action;
    private String result;

    public StarVO() {
    }

    public StarVO(String situation, String task, String action, String result) {
        this.situation = situation;
        this.task = task;
        this.action = action;
        this.result = result;
    }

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