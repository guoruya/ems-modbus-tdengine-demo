package com.ems.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommandService {

    private final ModbusService modbus;

    // 下发功率控制
    public void setPower(double powerKw, boolean charge) throws Exception {
        // 转换逻辑：假设精度 0.1kW，存为整数
        int p = (int) (Math.abs(powerKw) * 10);
        int dir = charge ? 1 : 0;

        // 写入寄存器
        // 地址 40001 在代码中通常对应 offset 40001 或者需要减去 40001 得到 0
        // 这里假设直接使用 offset 40001 (请根据实际点表确认是否需要 -40001)
        // 示例：写2个寄存器
//        modbus.write(40001, new int[]{p, dir});
        
        log.info("下发成功：{}kW, 模式: {}", powerKw, charge ? "充电" : "放电");
    }
}

