package com.ems.controller;

import com.ems.service.CommandService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class StationController {

    private final CommandService commandService;
    private final StringRedisTemplate redis;

    // 获取实时数据
    @GetMapping("/realtime")
    public String realtime() {
        String data = redis.opsForValue().get("realtime:station1");
        return data != null ? data : "{\"msg\": \"No data yet\"}";
    }

    // 下发功率（测试用）
    // URL: POST /api/power?kw=10.5&charge=true
    @PostMapping("/power")
    public String setPower(@RequestParam double kw, @RequestParam boolean charge) {
        try {
            commandService.setPower(kw, charge);
            return "OK";
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }
}

