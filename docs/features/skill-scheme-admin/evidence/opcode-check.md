# SKILL_STAT_OVERRIDE opcode 双端核对（2026-11-23）

结论：选用 `0x3745`。

## 客户端 PacketSwitch.cpp 已占用 0x37xx（grep 实证）
- :328 `DPT_TRACKER=0x3714`
- :329 `CHAT_EMOTICON=0x3716`
- :330 `DAILY_CHECKIN=0x3718`
- :420 `LIMIT_BREAK_SYNC=0x3730`
- :422 `CASHSHOP_WINDOW_SYNC=14129(0x3731)`
- :434 `WEATHER_SYNC=0x373D`
- :435 `LAMP_PREVIEW=0x373F`
- :437 `WEATHER_INTENSITY=0x3741`
- :439 `SIDE_MENU_SYNC=0x3743` ← **旧计划误判为空闲，实为已占用**
- :441 `WITCH_FOREST_SNAPSHOT=0x371A`
- :443 `BREAKTHROUGH_STONE_SNAPSHOT=0x371C`
- :445 `ENHANCE_RESULT=0x371E`

## 服务端 SendOpcode.java 已占用
- :358 `DPT_TRACKER=0x3714`、:359 `LIMIT_BREAK_SYNC=0x3730`、:361 `CASHSHOP_WINDOW_SYNC=0x3731`
- :366 `WEATHER_SYNC=0x373D`、:369 `LAMP_PREVIEW=0x373F`、:372 `WEATHER_INTENSITY=0x3741`
- :379-385 `WITCH_FOREST_SNAPSHOT=0x371A` / `BREAKTHROUGH_STONE_SNAPSHOT=0x371C` / `ENHANCE_RESULT=0x371E`

## 裁决
- `0x3743` 冲突（客户端 SIDE_MENU_SYNC）→ 弃用。
- `0x3744` 保留 recv twin（沿用天气系统偶/奇约定）→ 不用。
- `0x3745` 双端 grep 均无命中 → 选用；服务端 `SendOpcode.java:400`，客户端 `PacketSwitch.cpp:441/824/1229`。

## 时间单位交叉验证
- `StatEffect.loadFromData:241` `ret.duration = DataTool.getIntConvert("time", source, -1)`（不乘 1000）。
- `AbstractDealDamageHandler:432` `SECONDS.toMillis(SkillFactory.getSkill(...).getEffect(...).getDuration())`（getDuration 按秒）。
- 故 s9 `duration` 存秒；`applySchemeFields` 的 `time` 必须直接赋值（已修正，曾写 *1000 是 bug）。
