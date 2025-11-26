package com.ems.controller;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatisticsController {

    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;

    /**
     * 获取实时数据
     */
    @GetMapping("/realtime")
    public Map<String, Object> getRealtime() {
        Map<String, Object> result = new HashMap<>();
        result.put("wind_tower", redis.opsForValue().get("realtime:wind_tower"));
        result.put("substation", redis.opsForValue().get("realtime:substation"));
        return result;
    }

    /**
     * 按小时统计风速和温度
     * @param hours 查询最近N小时，默认24小时
     */
    @GetMapping("/wind/hourly")
    public List<Map<String, Object>> getHourlyWindStats(@RequestParam(defaultValue = "24") int hours) {
        // 参数验证
        if (hours <= 0 || hours > 24 * 30) {
            hours = 24; // 设置默认值
        }
        
        String sql = """
            SELECT 
                _wstart AS hour,
                AVG(ws_100) AS avg_windspeed_100m,
                AVG(ws_50) AS avg_windspeed_50m,
                AVG(temperature) AS avg_temp,
                AVG(humidity) AS avg_humidity
            FROM wind_tower_1
            WHERE ts >= NOW - %dh
            INTERVAL(1h)
            ORDER BY hour DESC
            """.formatted(hours);
        
        return jdbc.queryForList(sql);
    }

    @GetMapping("/power/daily")
    public List<Map<String, Object>> getDailyPowerStats(@RequestParam(defaultValue = "7") int days) {
        // 参数验证
        if (days <= 0 || days > 365) {
            days = 7; // 设置默认值或抛出异常
        }

        String sql = """
        SELECT 
            _wstart AS day,
            AVG(active_power) AS avg_power,
            MAX(active_power) AS max_power,
            MIN(active_power) AS min_power
        FROM substation_1
        WHERE ts >= NOW - %dd
        INTERVAL(1d)
        ORDER BY day DESC
        """.formatted(days);

        return jdbc.queryForList(sql);
    }

    /**
     * 按月统计发电量
     * @param months 查询最近N个月，默认12个月
     */
    @GetMapping("/power/monthly")
    public List<Map<String, Object>> getMonthlyPowerStats(@RequestParam(defaultValue = "12") int months) {
        // 参数验证
        if (months <= 0 || months > 365) {
            months = 12; // 设置默认值
        }
        
        String sql = """
            SELECT 
                _wstart AS month,
                MAX(month_energy) - MIN(month_energy) AS monthly_energy,
                AVG(active_power) AS avg_power
            FROM substation_1
            WHERE ts >= NOW - %dd
            INTERVAL(30d)
            ORDER BY month DESC
            """.formatted(months * 30);

        return jdbc.queryForList(sql);
    }

    /**
     * 自定义时间范围统计
     */
    @PostMapping("/custom")
    public Map<String, Object> getCustomStats(@RequestBody CustomQueryRequest request) {
        Map<String, Object> result = new HashMap<>();
        
        // 风速统计
        if (request.isIncludeWind()) {
            String windSql = """
                SELECT 
                    AVG(ws_100) AS avg_windspeed,
                    MAX(ws_100) AS max_windspeed,
                    MIN(ws_100) AS min_windspeed,
                    AVG(temperature) AS avg_temp
                FROM wind_tower_1
                WHERE ts >= ? AND ts < ?
                """;
            result.put("wind_stats", jdbc.queryForMap(windSql, request.getStartTime(), request.getEndTime()));
        }
        
        // 功率统计
        if (request.isIncludePower()) {
            String powerSql = """
                SELECT 
                    AVG(active_power) AS avg_power,
                    MAX(active_power) AS max_power,
                    MIN(active_power) AS min_power,
                    SUM(day_energy) AS total_energy
                FROM substation_1
                WHERE ts >= ? AND ts < ?
                """;
            result.put("power_stats", jdbc.queryForMap(powerSql, request.getStartTime(), request.getEndTime()));
        }
        
        return result;
    }

    /**
     * 获取历史曲线数据（用于图表展示）
     */
    @GetMapping("/history/curve")
    public Map<String, Object> getHistoryCurve(
            @RequestParam long startTime,
            @RequestParam long endTime,
            @RequestParam(defaultValue = "5m") String interval) {
        
        Map<String, Object> result = new HashMap<>();
        
        // 风速曲线
        String windSql = String.format("""
            SELECT 
                _wstart AS time,
                AVG(ws_100) AS windspeed,
                AVG(temperature) AS temperature
            FROM wind_tower_1
            WHERE ts >= %d AND ts < %d
            INTERVAL(%s)
            ORDER BY time
            """, startTime, endTime, interval);
        result.put("wind_curve", jdbc.queryForList(windSql));
        
        // 功率曲线
        String powerSql = String.format("""
            SELECT 
                _wstart AS time,
                AVG(active_power) AS power
            FROM substation_1
            WHERE ts >= %d AND ts < %d
            INTERVAL(%s)
            ORDER BY time
            """, startTime, endTime, interval);
        result.put("power_curve", jdbc.queryForList(powerSql));
        
        return result;
    }

    @Data
    static class CustomQueryRequest {
        private Long startTime;
        private Long endTime;
        private boolean includeWind = true;
        private boolean includePower = true;
    }
}

