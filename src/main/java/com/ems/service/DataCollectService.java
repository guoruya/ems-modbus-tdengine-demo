package com.ems.service;

import com.alibaba.fastjson.JSONObject;
import com.ems.config.ModbusConfig;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class DataCollectService {

    private final ModbusService modbus;
    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbc;
    private final ModbusConfig config;

    // 使用 SpEL 引用配置中的采集周期，注意单位转换
    @Scheduled(fixedDelayString = "${modbus.read-interval-seconds}000")
    public void collect() {
        try {
            // 读取完整的 64 个寄存器（覆盖测风塔和升压站）
            int[] regs = modbus.readInputRegisters(0, 64);

            // === 解析测风塔数据 (地址 0-39) ===
            WindTowerData windData = WindTowerData.builder()
                    .ts(System.currentTimeMillis())
                    .ws_10(ModbusService.registersToFloat(regs[0], regs[1]))     // 10米风速
                    .wd_10(ModbusService.registersToFloat(regs[2], regs[3]))     // 10米风向
                    .ws_30(ModbusService.registersToFloat(regs[4], regs[5]))     // 30米风速
                    .wd_30(ModbusService.registersToFloat(regs[6], regs[7]))     // 30米风向
                    .ws_50(ModbusService.registersToFloat(regs[8], regs[9]))     // 50米风速
                    .wd_50(ModbusService.registersToFloat(regs[10], regs[11]))   // 50米风向
                    .ws_60(ModbusService.registersToFloat(regs[12], regs[13]))   // 60米风速
                    .wd_60(ModbusService.registersToFloat(regs[14], regs[15]))   // 60米风向
                    .ws_70(ModbusService.registersToFloat(regs[16], regs[17]))   // 70米风速
                    .wd_70(ModbusService.registersToFloat(regs[18], regs[19]))   // 70米风向
                    .ws_80(ModbusService.registersToFloat(regs[20], regs[21]))   // 80米风速
                    .wd_80(ModbusService.registersToFloat(regs[22], regs[23]))   // 80米风向
                    .ws_90(ModbusService.registersToFloat(regs[24], regs[25]))   // 90米风速
                    .wd_90(ModbusService.registersToFloat(regs[26], regs[27]))   // 90米风向
                    .ws_100(ModbusService.registersToFloat(regs[28], regs[29]))  // 100米风速
                    .wd_100(ModbusService.registersToFloat(regs[30], regs[31]))  // 100米风向
                    .ws_hub(ModbusService.registersToFloat(regs[32], regs[33]))  // 轮毂高度风速
                    .wd_hub(ModbusService.registersToFloat(regs[34], regs[35]))  // 轮毂高度风向
                    .temperature(ModbusService.registersToFloat(regs[36], regs[37])) // 温度
                    .humidity(ModbusService.registersToFloat(regs[38], regs[39]))    // 湿度
                    .build();

            // === 解析升压站数据 (地址 40-63) ===
            SubstationData substationData = SubstationData.builder()
                    .ts(System.currentTimeMillis())
                    .pressure(ModbusService.registersToFloat(regs[40], regs[41]))     // 气压
                    .air_density(ModbusService.registersToFloat(regs[42], regs[43]))  // 空气密度
                    .limit_power(ModbusService.registersToFloat(regs[44], regs[45]))  // 限电功率
                    .is_limit(ModbusService.registersToFloat(regs[46], regs[47]))     // 建设限电
                    .active_power(ModbusService.registersToFloat(regs[48], regs[49])) // 并网功率
                    .power_avg(ModbusService.registersToFloat(regs[50], regs[51]))    // 并网功率平均值
                    .power_max(ModbusService.registersToFloat(regs[52], regs[53]))    // 并网功率最大值
                    .power_min(ModbusService.registersToFloat(regs[54], regs[55]))    // 并网功率最小值
                    .reactive_power(ModbusService.registersToFloat(regs[56], regs[57])) // 并网无功
                    .day_energy(ModbusService.registersToFloat(regs[58], regs[59]))   // 日发电量
                    .month_energy(ModbusService.registersToFloat(regs[60], regs[61])) // 当月电量
                    .build();

            // 1. 存 Redis (分别存两份)
            redis.opsForValue().set("realtime:wind_tower", JSONObject.toJSONString(windData), 60, TimeUnit.SECONDS);
            redis.opsForValue().set("realtime:substation", JSONObject.toJSONString(substationData), 60, TimeUnit.SECONDS);

            // 2. 存 TDengine (两张子表)
            // 注意：如果使用 REST 驱动，需要用字符串拼接而非 PreparedStatement
            String windSql = String.format(
                "INSERT INTO wind_tower_1 VALUES(%d, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, 0.0)",
                windData.getTs(), windData.getWs_10(), windData.getWd_10(),
                windData.getWs_30(), windData.getWd_30(), windData.getWs_50(), windData.getWd_50(),
                windData.getWs_60(), windData.getWd_60(), windData.getWs_70(), windData.getWd_70(),
                windData.getWs_80(), windData.getWd_80(), windData.getWs_90(), windData.getWd_90(),
                windData.getWs_100(), windData.getWd_100(), windData.getWs_hub(), windData.getWd_hub(),
                windData.getTemperature(), windData.getHumidity()
            );
            jdbc.execute(windSql);

            String substationSql = String.format(
                "INSERT INTO substation_1 VALUES(%d, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, %f, 0.0)",
                substationData.getTs(), substationData.getPressure(), substationData.getAir_density(),
                substationData.getLimit_power(), substationData.getIs_limit(), substationData.getActive_power(),
                substationData.getPower_avg(), substationData.getPower_max(), substationData.getPower_min(),
                substationData.getReactive_power(), substationData.getDay_energy(), substationData.getMonth_energy()
            );
            jdbc.execute(substationSql);
            
            log.info("采集成功 - 风速(100m)={}m/s, 温度={}°C, 功率={}kW, 日发电量={}kWh", 
                     String.format("%.2f", windData.getWs_100()), 
                     String.format("%.2f", windData.getTemperature()), 
                     String.format("%.2f", substationData.getActive_power()), 
                     String.format("%.2f", substationData.getDay_energy()));

        } catch (Exception e) {
            log.error("采集失败: {}", e.getMessage(), e);
        }
    }

    @Data
    @Builder
    static class WindTowerData {
        private Long ts;
        private Float ws_10, wd_10;
        private Float ws_30, wd_30;
        private Float ws_50, wd_50;
        private Float ws_60, wd_60;
        private Float ws_70, wd_70;
        private Float ws_80, wd_80;
        private Float ws_90, wd_90;
        private Float ws_100, wd_100;
        private Float ws_hub, wd_hub;
        private Float temperature, humidity;
    }

    @Data
    @Builder
    static class SubstationData {
        private Long ts;
        private Float pressure, air_density;
        private Float limit_power, is_limit;
        private Float active_power, power_avg, power_max, power_min;
        private Float reactive_power;
        private Float day_energy, month_energy;
    }
}

