# TDengine 数据库初始化脚本

## 创建数据库
```sql
DROP DATABASE IF EXISTS ems_db;
CREATE DATABASE ems_db KEEP 365 DURATION 10 BUFFER 16;
USE ems_db;
```

## 1. 测风塔数据超级表
```sql
CREATE STABLE IF NOT EXISTS wind_tower_data (
    ts TIMESTAMP,
    ws_10 FLOAT,
    wd_10 FLOAT,
    ws_30 FLOAT,
    wd_30 FLOAT,
    ws_50 FLOAT,
    wd_50 FLOAT,
    ws_60 FLOAT,
    wd_60 FLOAT,
    ws_70 FLOAT,
    wd_70 FLOAT,
    ws_80 FLOAT,
    wd_80 FLOAT,
    ws_90 FLOAT,
    wd_90 FLOAT,
    ws_100 FLOAT,
    wd_100 FLOAT,
    ws_hub FLOAT,
    wd_hub FLOAT,
    temperature FLOAT,
    humidity FLOAT,
    reserved FLOAT
) TAGS (
    station_id BINARY(32),
    location BINARY(64)
);
```

## 2. 升压站数据超级表
```sql
CREATE STABLE IF NOT EXISTS substation_data (
    ts TIMESTAMP,
    pressure FLOAT,
    air_density FLOAT,
    limit_power FLOAT,
    is_limit FLOAT,
    active_power FLOAT,
    power_avg FLOAT,
    power_max FLOAT,
    power_min FLOAT,
    reactive_power FLOAT,
    day_energy FLOAT,
    month_energy FLOAT,
    reserved FLOAT
) TAGS (
    station_id BINARY(32),
    location BINARY(64)
);
```

## 3. 创建子表（根据实际站点创建）
```sql
-- 测风塔子表
CREATE TABLE IF NOT EXISTS wind_tower_1 USING wind_tower_data TAGS('tower_1', 'Beijing');

-- 升压站子表
CREATE TABLE IF NOT EXISTS substation_1 USING substation_data TAGS('substation_1', 'Beijing');
```

## 4. 常用查询示例

### 查询最近10条测风塔数据
```sql
SELECT * FROM wind_tower_1 ORDER BY ts DESC LIMIT 10;
```

### 按小时统计平均风速
```sql
SELECT 
    _wstart AS hour,
    AVG(ws_100) AS avg_windspeed_100m,
    AVG(temperature) AS avg_temp
FROM wind_tower_1
WHERE ts >= NOW - 1d
INTERVAL(1h);
```

### 按天统计发电量
```sql
SELECT 
    _wstart AS day,
    MAX(day_energy) AS total_daily_energy,
    AVG(active_power) AS avg_power
FROM substation_1
WHERE ts >= NOW - 30d
INTERVAL(1d);
```

### 按月统计
```sql
SELECT 
    _wstart AS month,
    MAX(month_energy) AS total_monthly_energy
FROM substation_1
WHERE ts >= NOW - 365d
INTERVAL(30d);
```

