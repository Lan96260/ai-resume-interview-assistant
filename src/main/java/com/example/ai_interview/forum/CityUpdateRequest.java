package com.example.ai_interview.forum;

import jakarta.validation.constraints.Size;

import java.util.List;

/** 关注城市全量覆盖请求（M5 13.3 节）。 */
public class CityUpdateRequest {

    @Size(max = 5, message = "最多关注 5 个城市")
    private List<String> cities;

    public List<String> getCities() {
        return cities;
    }

    public void setCities(List<String> cities) {
        this.cities = cities;
    }
}