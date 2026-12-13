package com.example.ai_interview.forum;

/** 关注城市（M5 13.3 节），city 为带"市"的全称。 */
public class CityFollowVO {

    private String province;
    private String city;

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }
}