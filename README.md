# EMS 单站直连 Modbus 演示项目

## 完整功能说明

本项目已实现：
1. ✅ Modbus TCP 连接并成功读取 64 个寄存器
2. ✅ 测风塔 + 升压站两套独立数据表
3. ✅ 实时数据存 Redis
4. ✅ 历史数据存 TDengine
5. ✅ 统计查询 API（按小时/天/月）

---

## 一、环境准备

### 1. 启动中间件
```bash
# TDengine
docker run -d --name tdengine -p 6030:6030 -p 6041:6041 tdengine/tdengine:latest

# Redis
docker run -d --name redis -p 6379:6379 redis:7-alpine
```

### 2. 初始化 TDengine 数据库
登录 TDengine 客户端或 Web 界面，执行 `tdengine_init.sql` 文件中的 SQL：

```bash
taos < tdengine_init.sql
```

或者逐条执行：
```sql
CREATE DATABASE ems_db KEEP 365;
USE ems_db;

-- 创建超级表（见 tdengine_init.sql）
CREATE STABLE wind_tower_data (...) TAGS (...);
CREATE STABLE substation_data (...) TAGS (...);

-- 创建子表
CREATE TABLE wind_tower_1 USING wind_tower_data TAGS('tower_1', 'Beijing');
CREATE TABLE substation_1 USING substation_data TAGS('substation_1', 'Beijing');
```

---

## 二、运行项目

### 1. 修改配置
编辑 `src/main/resources/application.yml`：
- `modbus.host`: 设备 IP（当前 `10.40.129.11`）
- `modbus.slave-id`: 从站 ID（当前 `1`）
- TDengine / Redis 地址

### 2. 启动
```bash
mvn clean package
java -jar target/ems-single-station-1.0.0.jar
```

或使用 Maven 插件：
```bash
mvn spring-boot:run
```

---

## 三、数据采集说明

### 采集范围
- **测风塔数据（地址 0-39，共 20 个 float）**:
  - 10米/30米/50米/60米/70米/80米/90米/100米 风速&风向
  - 轮毂高度风速&风向
  - 温度、湿度
  
- **升压站数据（地址 40-63，共 12 个 float）**:
  - 气压、空气密度
  - 限电功率、建设限电
  - 并网功率（实时/平均/最大/最小）
  - 并网无功
  - 日发电量、月电量

### 存储方式
1. **Redis**: 实时数据缓存（60秒过期）
   - Key: `realtime:wind_tower`
   - Key: `realtime:substation`

2. **TDengine**: 历史数据（永久保存）
   - 表: `wind_tower_1`
   - 表: `substation_1`

---

## 四、API 接口文档

### 基础 URL
`http://localhost:8180/api`

### 1. 获取实时数据
```http
GET /api/stats/realtime
```
**响应示例**:
```json
{
  "wind_tower": "{\"ts\":1700123456789,\"ws_100\":12.5,...}",
  "substation": "{\"ts\":1700123456789,\"active_power\":1250.0,...}"
}
```

### 2. 按小时统计风速
```http
GET /api/stats/wind/hourly?hours=24
```
**参数**:
- `hours`: 最近N小时（默认24）

**响应示例**:
```json
[
  {
    "hour": "2025-11-21 14:00:00",
    "avg_windspeed_100m": 8.5,
    "avg_windspeed_50m": 7.2,
    "avg_temp": 15.3,
    "avg_humidity": 65.2
  }
]
```

### 3. 按天统计发电量
```http
GET /api/stats/power/daily?days=30
```
**参数**:
- `days`: 最近N天（默认30）

**响应示例**:
```json
[
  {
    "day": "2025-11-21",
    "daily_energy": 12500.5,
    "avg_power": 520.3,
    "max_power": 1800.0,
    "min_power": 0.0
  }
]
```

### 4. 按月统计发电量
```http
GET /api/stats/power/monthly?months=12
```

### 5. 自定义时间范围统计
```http
POST /api/stats/custom
Content-Type: application/json

{
  "startTime": 1700000000000,
  "endTime": 1700100000000,
  "includeWind": true,
  "includePower": true
}
```

### 6. 历史曲线数据（用于图表）
```http
GET /api/stats/history/curve?startTime=1700000000000&endTime=1700100000000&interval=5m
```
**参数**:
- `startTime`: 开始时间戳（毫秒）
- `endTime`: 结束时间戳（毫秒）
- `interval`: 采样间隔（1m/5m/10m/1h等）

---

## 五、常见问题

### 1. Modbus 连接超时
- 确认设备 IP 和端口
- 检查 Slave ID 是否正确
- 使用 Modbus Poll 等工具验证连接

### 2. TDengine 插入失败
- 确保数据库和表已创建
- 检查字段数量和类型是否匹配

### 3. Redis 连接失败
- 确认 Redis 是否启动
- 检查密码配置

---

## 六、项目结构
```
ems-single-station/
├── pom.xml
├── tdengine_init.sql          # TDengine 初始化脚本
├── README.md
└── src/main/
    ├── java/com/ems/
    │   ├── EmsApplication.java
    │   ├── config/
    │   │   └── ModbusConfig.java
    │   ├── service/
    │   │   ├── ModbusService.java      # Modbus 通信
    │   │   └── DataCollectService.java # 数据采集
    │   └── controller/
    │       ├── StationController.java   # 基础接口
    │       └── StatisticsController.java # 统计接口
    └── resources/
        └── application.yml
```

---

## 七、下一步扩展建议

1. **多站点支持**: 配置多个 Modbus 地址
2. **告警功能**: 当风速/功率超阈值时发送通知
3. **数据可视化**: 集成 Grafana 或自建前端
4. **数据导出**: 支持 Excel/CSV 导出
5. **历史数据回放**: 查看某一天的完整数据曲线
