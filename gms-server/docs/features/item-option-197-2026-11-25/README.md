# 197 TMS280 潜能 Option 数据移植（6 位 option id）

> 实现日期：2026-11-25 ｜ 范围：仅服务端数据层与 Provider，未改协议 / DB / 客户端
> 用户拍板：「整体切到 197 的 6 位 option id，三端同步」

## 1. 目标与结论

把 197 TMS280 的 `ItemOption.img.xml`（1.99MB，751 个 6 位 option id，每 id 20–25 级，中文文案模板）接入 s9，
替换 `PotentialStatProvider` 旧的「按品级猜 PAD_R/MAD_R 重建值」逻辑，改为按 Equip 槽位存的 option id 查真实数据。

## 2. 改动文件与关键行号

| 文件 | 关键行 | 内容 |
| --- | --- | --- |
| `src/main/java/org/gms/server/ItemOptionData.java` | 全文（新建） | 单例 + 懒加载；用 `DataProviderFactory.getDataProvider(WZFiles.ITEM).getData("ItemOption.img")` 走 s9 Data API；`Map<Integer, List<OptionLevel>>`，每级 `EnumMap<OptionType, Integer>` |
| 同上 | `ensureLoaded()` | 懒加载 + 解析失败优雅降级为空 Map + WARN，不影响启动；`loaded` 先置位避免重复解析 2MB XML |
| 同上 | `parseOption()` | 6 位零填充 id → int；info 取中文文案；level 取每级 int 节点；未知键汇总 WARN 不阻断；等级洞补 `EMPTY` |
| 同上 | `getOption/getStatValue/getString/getAllIds` | 4 个查询 API；无数据返回 null/0，不猜值 |
| 同上 | `OptionType`（嵌套 enum，约 205 行起） | 覆盖 XML 实测 57 个属性键（含 optionType/reqLevel/prop/time/level 等辅助键），`fromXmlName` 大小写敏感 |
| `src/main/java/org/gms/combat/provider/PotentialStatProvider.java` | 全文（重写） | 删除 `GRADE_*` 重建值；按 5 槽 id 查 ItemOptionData，映射 6 个键到 CombatStatType |
| 同上 | `appendLine()` | 满级取数据；`sourceId = potential:<槽>:slot<位置>:id<id>:lv<等级>` |
| 同上 | `resolveLevel()` | 固定取 `levels.size()`（满级）。**不用 `eq.getItemLevel()`**：那是装备升级等级，与 197 独立 optionLevel 语义无关；不改协议/DB 的前提下这是唯一诚实的等级来源 |
| 同上 | `incDAMr` 分叉 | 同级 `boss=1` → `BOSS_DAM_R`，否则 `DAM_R`（197 文案实测：19 个 option 带 boss 标记，17 个不带，语义不同） |

## 3. 属性映射表

| 197 属性名 | CombatStatType | 说明 |
| --- | --- | --- |
| `incPADr` | `PAD_R` | 攻击力% |
| `incMADr` | `MAD_R` | 魔法力% |
| `incDAMr` | `DAM_R` | 伤害%（无 boss 标记时） |
| `incDAMr` + `boss=1` | `BOSS_DAM_R` | 首领伤害%（文案：攻击首领怪物时的伤害） |
| `incCr` | `CRIT_RATE` | 暴击率% |
| `ignoreTargetDEF` | `IGNORE_PDR` | 无视防御率%（MULTIPLICATIVE_IGNORE） |

**无数据边界**：slot id=0 / option 表中无此 id / 该级无此属性 / 值为 0 → 不产出 Modifier，不回退旧猜测值。

## 4. 未映射属性清单（CombatStatType 无对应键）

以下 49 个键在 level 节点实际出现、已存入 `OptionLevel.stats`，但 s9 `CombatStatType` 枚举（共 10 项：
DAM_R/BOSS_DAM_R/NORMAL_DAM_R/FINAL_DAM_R/IGNORE_PDR/IGNORE_MDR/CRIT_RATE/CRIT_DAM/PAD_R/MAD_R）
没有对应语义键，本版**不映射**（避免臆造战斗计算规则）：

`DAMreflect`, `HP`, `MP`, `RecoveryHP`, `RecoveryMP`, `RecoveryUP`, `attackType`, `face`,
`ignoreDAM`, `ignoreDAMr`, `incAllskill`, `incAsrR`, `incCriticaldamageMax`, `incCriticaldamageMin`,
`incDEX`, `incDEXlv`, `incDEXr`, `incEXPr`, `incINT`, `incINTlv`, `incINTr`, `incJump`, `incLUK`,
`incLUKlv`, `incLUKr`, `incMAD`, `incMADlv`, `incMHP`, `incMHPlv`, `incMHPr`, `incMMP`, `incMMPr`,
`incMesoProp`, `incPAD`, `incPADlv`, `incPDD`, `incPDDr`, `incRewardProp`, `incSTR`, `incSTRlv`,
`incSTRr`, `incSpeed`, `incTerR`, `level`, `mpconReduce`, `optionType`, `prop`, `reduceCooltime`,
`reqLevel`, `time`

### 特例：`incCriticaldamage` → `CRIT_DAM`（可映射但本版未接）

`CombatStatType.CRIT_DAM("cd")` 语义上对应 `incCriticaldamage`（暴击伤害%），XML 中出现 200 次，
但用户任务书第 3 条明确列出的映射清单只有 6 项（不含此键）。本版按任务清单实现，**未接此映射**；
若确认要接，在 `PotentialStatProvider.appendLine()` 加一行 `addMapped(... incCriticaldamage, CRIT_DAM ...)`
即可（数据层已完整存储该值，无需改 ItemOptionData）。

## 5. 编码与数据完整性

- XML 声明 `encoding='utf-8'`，实测字节确为 UTF-8（DOM 按声明解析得到正确码点：
  id 301 文案码点 `[29190, 20987, 29575, 65306, ...]` = 「暴击率：」）。
- bash 终端里出现的 `?????` 是 MSYS 控制台显示编码假象，非文件问题；服务端 DOM 解析链路正确。

## 6. 验证记录

1. **编译**：`mvn -o compile -DskipTests -q` → `EXIT=0`，0 error（仅 mybatis-flex 注解处理器 INFO 输出）。
2. **冒烟测试**（临时测试类，跑完已删除，不入库）：用轻量 DOM Data 适配器驱动真实 `parseOption`：
   - 751 个 option 全部解析入库，`unknownKeys=[]`（OptionType 覆盖完整）；
   - 关键数值对照 XML 独立解析全部 OK：id301 incCr lv25=5、id401 ignoreTargetDEF lv25=3、
     id601 incDAMr lv25=3、id601 boss lv25=1、id1 incSTR lv25=6；
   - 中文文案码点验证正确。
3. **生产链路说明**：`ensureLoaded()` 走 `DataProviderFactory` → `WZFiles.ITEM.getLanguageFile()` 需要
   Spring context，因此冒烟测试改用 DOM 适配器绕开 Spring 静态初始化；生产环境服务端已启动 Spring，
   该链路与 `ItemInformationProvider` 构造器（:143）完全一致。

## 7. 风险与后续

- 等级取满级是保守值；后续若三端同步了独立 optionLevel 字段（需改协议/DB），改 `resolveLevel()` 一处即可。
- 新增 197 option id 后若出现未知属性键，加载时会 WARN 汇总；届时需评估是否补 `OptionType` 和映射。
- 未改 `Equip` / 协议 / DB / 客户端；本版只在战斗属性层消费真实潜能数据，面板显示等仍由客户端自理。
