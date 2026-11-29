# D3 每日签到 / 每日礼物协议字段变更（服务端 → 客户端对接）

> 变更时间：2026-11-26（Asia/Shanghai）　变更范围：仅服务端发包，既有字段顺序与字节类型**不变**，新字段一律**追加到包尾**（向后兼容）。
> 客户端对接人：lead（并行修改 `E:\project\MapleStory-Client` 的 `UIDailyCheckin` / `UIDailyGift` handler）。

## 1. 0x3718 每日签到快照（`SendOpcode.DAILY_CHECKIN`）

写出位置：`gms-server/src/main/java/org/gms/util/PacketCreator.java` → `dailyCheckinSnapshot(...)`（约 L344–365）。

### 完整字节布局（旧字段 + D3 追加）

| 序 | 字段 | 类型 | 字节数 | 说明 |
| --- | --- | --- | --- | --- |
| 1 | respType | byte | 1 | 固定 1（快照） |
| 2 | currentDay | byte | 1 | 当前可领日；冷却中为最后已领日 |
| 3 | claimedMask | int | 4 | 28 位已领位图（bit0=第1天） |
| 4 | justClaimed | byte | 1 | 本次刚领取的日（0=无） |
| 5 | count | byte | 1 | 固定 28 |
| 6 | iconItemIds[1..28] | int × 28 | 112 | 每天主图标道具 ID |
| 7 | tooltips[1..28] | string × 28 | 变长 | `writeString` = `writeShort(len) + len 字节` |
| **8（D3 追加）** | **rewardCounts[1..28]** | **int × 28** | **112** | **每天道具数量，顺序 d=1..28，与 iconItemIds/tooltips 一一对应** |

### 客户端读取方式

读完 28 个 tooltip 后，**连续读 28 个 int** 即得 `rewardCounts`。无前置长度字段（数量固定 28 = `CYCLE_DAYS`）。

### 数值口径

- `rewardCounts[d-1] = DailyCheckinRewards.count(d)` = 当天 `grants[0].qty()`（主 icon 对应道具的数量）。
- 多 grants 时只展示主道具数量；mesos **不折入** count，仍只在 tooltip 里展示。
- 配置来源：DB 表 `xy_daily_checkin_reward.grants_json` 的 `itemId/qty`（DB 权威，表空回退 Java 常量表），与 tooltip 的 `xN` 同源，不会出现"图标显示 x5、数量显示 x1"不一致。

### 数量来源实现位置

`gms-server/src/main/java/org/gms/server/DailyCheckinRewards.java` → 新增 `public static int count(int day)`（约 L78–88）。

## 2. 0x3722 每日礼物快照（`SendOpcode.DAILY_GIFT_SNAPSHOT`，respType=0）

写出位置：`gms-server/src/main/java/org/gms/util/PacketCreator.java` → `dailyGiftSnapshot(...)`（约 L367–397）。

### 完整字节布局（旧字段 + D3 追加）

| 序 | 字段 | 类型 | 字节数 | 说明 |
| --- | --- | --- | --- | --- |
| 1 | respType | byte | 1 | 固定 0（快照）；respType=1 是领奖结果，布局不变 |
| 2 | currentDay | byte | 1 | 当前可领日；冷却中为最后已领日 |
| 3 | claimedMask | int | 4 | 28 位已领位图（bit0=第1天） |
| 4 | levelMin | byte | 1 | 固定 33 |
| 5 | questDone | byte | 1 | 0/1 |
| 6 | killCount | int | 4 | 真实 quest 进度 0..300 |
| 7 | premiumLeft | byte | 1 | 月内剩余次数（本端固定 1） |
| 8 | rewardItemIds[1..28] | int × 28 | 112 | 每天奖励道具 ID |
| 9 | rewardCounts[1..28] | int × 28 | 112 | 每天奖励数量 |
| **10（D3 追加）** | **startMonth** | **byte** | **1** | 活动起始月（1..12） |
| **11（D3 追加）** | **startDay** | **byte** | **1** | 活动起始日 |
| **12（D3 追加）** | **endMonth** | **byte** | **1** | 活动结束月 |
| **13（D3 追加）** | **endDay** | **byte** | **1** | 活动结束日 |

### 客户端读取方式

读完 28 个 `rewardCounts` 后，**连续读 4 个 byte**：`(startMonth, startDay, endMonth, endDay)`，替换 `UIDailyGift` 里写死的假日期（当前为 10/1~10/31）。

### 日期口径

服务端在发包时按 `LocalDate.now()` 取**当前自然月**：`start = (当月, 1)`，`end = (当月, 当月最后一日)`。与 `DailyGiftStore.monthKey(YYYYMM)` 的跨月重置语义一致。年份不进协议（4 字节足够渲染月/日区间）。

实现位置：`gms-server/src/main/java/org/gms/server/DailyGiftRewards.java` → 新增 `record Period(...)` 与 `currentPeriod()`（约 L34–47）。

## 3. claimed_mask 跨天语义说明（**未改动，语义正确**）

服务端状态：`DailyCheckinStore.State.claimableNow()` / `DailyGiftStore.State.claimableNow()`。

- **24 小时内**：不可重复领（返回 0），`claimedMask` 保持不变 → 已领过的天数仍显示"已领取"。这是正确行为，**不是 bug**。
- **距上次领奖 > 48 小时** 或 **满 28 天**：重置 `day=0, claimedMask=0`，开启新周期。
- **24~48 小时之间**：继续当前 28 天滚动周期，可领次日。

即：这是 **28 天滚动周期** 语义，不是"按自然日 0 点全部清零"。用户看到的"新的一天出现 2 个已领取"是连续签到的正常表现（昨天领过=已领），无需修复。两份 Store 的 `LAPSE_MS = 2×24h` 重置逻辑均已正确实现，本次不改。

## 4. 向后兼容性

- 既有字段（顺序、字节类型、字节数）**零改动**；新字段仅在包尾。
- 旧客户端：不会读尾部新增字段，行为不变（其 handler 读完既有字段即结束）。
- 新客户端：按上表在读完后追加读取即可。
- 所有调用方（`DailyCheckinHandler`、`DailyGiftHandler`、`CheckinCommand`、`DailyGiftCommand`）签名不变，无需改动。

## 5. 构建验证

- 命令：`mvn -pl gms-server compile`（JDK 21 / Maven 3.9.16）
- 结果：`BUILD SUCCESS`，Total time 2.970 s，2026-11-26T22:39:20+08:00。

## 6. 修改文件清单

| 文件 | 变更 |
| --- | --- |
| `gms-server/src/main/java/org/gms/util/PacketCreator.java` | `dailyCheckinSnapshot` 包尾追加 28×writeInt；`dailyGiftSnapshot` 包尾追加 4×writeByte |
| `gms-server/src/main/java/org/gms/server/DailyCheckinRewards.java` | 新增 `count(int day)`（grants[0].qty） |
| `gms-server/src/main/java/org/gms/server/DailyGiftRewards.java` | 新增 `Period` record + `currentPeriod()`（当前自然月区间） |
| 本文件 | 协议字段变更说明（客户端对接用） |

未改动：`DailyCheckinStore.java` / `DailyGiftStore.java`（跨天语义已正确）、两个 Handler、两个 GM 命令、`V1.11.27__daily_rewards_config.sql`（无需 DDL/DML）。
