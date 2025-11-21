package com.ems.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "modbus")
@Data
public class ModbusConfig {
    private String host = "127.0.0.1";
    private int port = 502;
    private int slaveId = 1;
    private int readIntervalSeconds = 10;
}

