package com.example.ai_interview.market;

/** 岗位分类及以上统计（工作类型列表也由此接口下发）。 */
public class CategoryVO {

    private String category;
    /** 该分类在招数 */
    private Long count;

    public CategoryVO() {
    }

    public CategoryVO(String category, Long count) {
        this.category = category;
        this.count = count;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Long getCount() {
        return count;
    }

    public void setCount(Long count) {
        this.count = count;
    }
}