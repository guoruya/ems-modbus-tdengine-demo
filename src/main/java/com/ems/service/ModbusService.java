package com.ems.service;

import com.ems.config.ModbusConfig;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.wimpi.modbus.ModbusException;
import net.wimpi.modbus.io.ModbusTCPTransaction;
import net.wimpi.modbus.msg.ReadInputRegistersRequest;
import net.wimpi.modbus.msg.ReadInputRegistersResponse;
import net.wimpi.modbus.msg.ReadMultipleRegistersRequest;
import net.wimpi.modbus.msg.ReadMultipleRegistersResponse;
import net.wimpi.modbus.net.TCPMasterConnection;
import net.wimpi.modbus.procimg.InputRegister;
import net.wimpi.modbus.procimg.Register;
import org.springframework.stereotype.Service;

import java.net.InetAddress;

@Service
@RequiredArgsConstructor
@Slf4j
public class ModbusService {

    private final ModbusConfig config;
    private TCPMasterConnection connection;

    @PostConstruct
    public void init() throws Exception {
        try {
             connection = new TCPMasterConnection(InetAddress.getByName(config.getHost()));
             connection.setPort(config.getPort());
             connection.setTimeout(5000); 
             connection.connect();
             
             log.info("Modbus TCP 连接成功: {}:{}, 超时=5000ms, SlaveID={}", 
                     config.getHost(), config.getPort(), config.getSlaveId());
        } catch (Exception e) {
            log.error("Modbus 连接初始化失败", e);
        }
    }

    @PreDestroy
    public void destroy() {
        if (connection != null && connection.isConnected()) {
            connection.close();
        }
    }

    // 读取输入寄存器 (功能码 04) - 使用底层 API 显式指定 Unit ID
    public int[] readInputRegisters(int start, int len) throws Exception {
        if (!connection.isConnected()) {
            connection.connect();
        }
        
        log.debug("准备读取 Input Registers: UnitID={}, Start={}, Count={}", config.getSlaveId(), start, len);
        
        // 创建请求，显式指定 Unit ID
        ReadInputRegistersRequest request = new ReadInputRegistersRequest(start, len);
        request.setUnitID(config.getSlaveId()); // 关键：显式设置 Unit ID
        
        // 创建事务并执行
        ModbusTCPTransaction transaction = new ModbusTCPTransaction(connection);
        transaction.setRequest(request);
        transaction.execute();
        
        // 获取响应
        ReadInputRegistersResponse response = (ReadInputRegistersResponse) transaction.getResponse();
        if (response == null) {
            throw new ModbusException("Response is null");
        }
        
        InputRegister[] registers = response.getRegisters();
        log.debug("成功读取 {} 个 Input Registers", registers.length);
        
        int[] values = new int[registers.length];
        for (int i = 0; i < registers.length; i++) {
            values[i] = registers[i].getValue();
        }
        return values;
    }

    // 读取保持寄存器 (功能码 03)
    public int[] readHoldingRegisters(int start, int len) throws Exception {
        if (!connection.isConnected()) {
            connection.connect();
        }
        
        ReadMultipleRegistersRequest request = new ReadMultipleRegistersRequest(start, len);
        request.setUnitID(config.getSlaveId());
        
        ModbusTCPTransaction transaction = new ModbusTCPTransaction(connection);
        transaction.setRequest(request);
        transaction.execute();
        
        ReadMultipleRegistersResponse response = (ReadMultipleRegistersResponse) transaction.getResponse();
        if (response == null) {
            throw new ModbusException("Response is null");
        }
        
        Register[] registers = response.getRegisters();
        int[] values = new int[registers.length];
        for (int i = 0; i < registers.length; i++) {
            values[i] = registers[i].getValue();
        }
        return values;
    }

    // 辅助：将 2 个寄存器值 (int) 转为 float (ABCD 顺序)
    public static float registersToFloat(int high, int low) {
        int asInt = (high << 16) | (low & 0xFFFF);
        return Float.intBitsToFloat(asInt);
    }

    // 旧的 read 方法保留兼容
    public int[] read(int start, int len) throws Exception {
        return readHoldingRegisters(start, len);
    }
}
