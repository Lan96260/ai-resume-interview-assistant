package com.example.ai_interview.forum;

import com.example.ai_interview.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 城市白名单目录（M5 13.2 节）。
 * <p>从 classpath:static/cities.json 加载，前后端共用同一份；city 只接受全称（带"市"），
 * 入库前一律过此白名单，不合法直接拒绝，杜绝「杭州/杭州市」混存导致的空列表问题。</p>
 */
@Component
public class CityCatalog {

    private static final Logger log = LoggerFactory.getLogger(CityCatalog.class);

    private final ObjectMapper objectMapper;
    private final Map<String, String> cityToProvince = new HashMap<>();
    private volatile List<Map<String, Object>> provinceList = List.of();

    public CityCatalog(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void load() {
        try {
            ClassPathResource resource = new ClassPathResource("static/cities.json");
            String json = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            Province[] provinces = objectMapper.readValue(json, Province[].class);
            List<Map<String, Object>> out = new ArrayList<>();
            for (Province p : provinces) {
                Map<String, Object> item = new HashMap<>();
                item.put("p", p.p);
                List<String> cities = new ArrayList<>();
                for (String c : p.c) {
                    String city = ensureSuffix(c);
                    cities.add(city);
                    cityToProvince.put(city, p.p);
                }
                item.put("c", cities);
                out.add(item);
            }
            provinceList = out;
            log.info("city catalog loaded: {} provinces, {} cities", out.size(), cityToProvince.size());
        } catch (Exception e) {
            // 城市目录加载失败：降级为空目录，过滤功能变为"全部"，不阻断模块启动
            log.error("city catalog load failed, degrade to empty", e);
            provinceList = List.of();
        }
    }

    /** 规范化城市名：缺"市"补"市"。 */
    public String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        return ensureSuffix(s);
    }

    /** 校验城市是否在白名单内，非法抛参数异常。 */
    public void requireValid(String city) {
        if (city == null || city.isBlank()) {
            return;
        }
        String normalized = ensureSuffix(city.trim());
        if (!cityToProvince.containsKey(normalized)) {
            throw BizException.param("城市不在支持列表中: " + city);
        }
    }

    public String provinceOf(String city) {
        return cityToProvince.get(ensureSuffix(city == null ? "" : city));
    }

    /** 返回省-市树（接口返回原始列表结构）。 */
    public List<Map<String, Object>> listProvinces() {
        return provinceList;
    }

    private String ensureSuffix(String city) {
        if (city == null || city.isBlank()) {
            return city;
        }
        if (city.endsWith("市") || city.endsWith("州") || city.endsWith("区")
                || city.endsWith("县") || city.endsWith("地区") || city.endsWith("盟")
                || city.equals("香港") || city.equals("澳门") || city.equals("台湾")) {
            return city;
        }
        return city + "市";
    }

    /** cities.json 的省结构。 */
    private record Province(String p, String[] c) {
    }
}