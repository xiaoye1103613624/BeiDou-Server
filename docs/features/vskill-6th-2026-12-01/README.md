# VSkill 效果体系完整移植（5转 40000-40005 + 6转 HEXA）

> 任务：在 BeiDou-Server_s9 实现完整 VSkill 效果体系，对照 197 权威链路。
> 授权：全职业完整移植（lead 授权）。
> 日期：2026-12-01。执行：full-engine-srv（子代理）。
> 状态：**源码/配置层闭环，编译通过；真机未验**。

---

## 1. 编译结果（闭环证据）

```
cd /e/project/BeiDou-Server_s9 && mvn -q -pl gms-server -am compile -DskipTests
MVN_EXITCODE=0
```

中间曾出现一次编译失败：`SkillSchemeService.java:137` 因新增 `getMobCount(Character)` 重载后，
我误删了无参 `getMobCount()` 导致全库无参调用失败。已补回无参 getter（StatEffect.java:1968），重跑 EXITCODE=0。

---

## 2. 关键事实（197 权威 vs s9 现状）

| 维度 | 197 权威 | s9 现状 | 本次处理 |
| --- | --- | --- | --- |
| isVSkill 判定 | SkillConstants.java:5719 / Skill.java:862，**仅 id/10000∈40000-40005** | 全局零命中 | 建统一判定：5转段 + 6转精确集合（HexaMatrixConstants 全量 connectSkill） |
| 6转技能归属 | HexaMatrixConstants.java:34-72 独立段 | HexaMatrixConstants 已有映射表 | 并入 isVSkill（用户授权扩展，超出197原口径，已标注） |
| 效果加载 | MapleStatEffectFactory.parseEval:33-127 全字段 | StatEffect:244 loadVSkillEffectFromCommon（仅40000-40005） | 统一走 Skill.isVSkill 判定，6转也走 common 公式 |
| 段数叠加 | MapleStatEffect:1890-1994 + PlayerStats:8112-8124 VCore加成 | getter 无 chr 重载；无 getSkillEffect/getStat API | 适配实现 chr 重载（职业特例照搬197行号，VCore 加成扩展点返回0） |
| 释放路由 | PlayerHandler:702-712 + MapleSkillHandler:141 VSkill路由 | SkillEffectHandler 白名单外丢弃 | VSkill 走通用广播 + showEffect_SkillUse + buff应用 |
| 特效包 | EffectPacket:52-54 showEffect_SkillUse | 无 | PacketCreator:3917 新增（effectId=1 showSkillEffect） |
| 6转 WZ | TMS282 evidence 114/1114 完整 | 仅 114.img.xml 空壳(maxLevel only) | 脚本生成 51 分卷（2权威+49框架） |
| 召唤逐段 | SummonPacket:142-173 AttackPair 多段 | SUMMON_ATTACK 用 SummonAttackEntry 单段，无 AttackPair | **未实现**（禁臆造，见第5节） |

---

## 3. 改动文件 + 行号 + 落地方式

### 1) isVSkill 公共判定
- `gms-server/src/main/java/org/gms/client/Skill.java:97` 实例 `isVSkill()`；`:101` 静态 `isVSkill(int)`。
  判定 = `id/10000∈[40000,40005]` 或 `HexaMatrixConstants.isSixthJobSkill(id)`。
  权威：197 Skill.java:862-874 + SkillConstants:5719。
- `gms-server/src/main/java/org/gms/constants/HexaMatrixConstants.java:35` 全量ID集合；
  `:608-615` static 构建 + INFO 日志；`:624` `isSixthJobSkill(int)` 精确查表（避免段号粗判误伤普通技能）。
  权威：197 HexaMatrixConstants.java:34-72（s9 同表 776 个 connectSkill，排除 STAT_CORE 50000xxx 后 516 个6转id）。
- 接入点：SkillFactory:395（加载）、SkillEffectHandler:87（释放）、StatEffect:1983/2045（段数判定）。

### 2) 6转 WZ XML 生成（脚本 `tools/gen_vskill_6th_xml.py`）
- 权威源：`docs/features/fifth-sixth-job-2026-11-30/evidence/tms282/skill/{114,1114}.img.xml`（TMS282，各15技能节点）。
- 产物：`gms-server/wz/Skill.wz/` 下 51 个 6转分卷：
  - `114.img.xml`（1587行）/`1114.img.xml`：逐字段复制权威 XML（damage/attackCount/mobCount/cooltime/mpCon/info/action 全部照抄）。
    例：1141500 = info.type=1/areaAttack=1、action=6thSpiritCaliber、common maxLevel30/mpCon1200/mobCount15/attackCount14/cooltime360/damage=232+8*x（权威 114.img.xml:1141500 节点）。
  - 其余49个分卷：每个6转id一个 skill 节点 + common/maxLevel=30 框架；**不写具体数值**（禁臆造），由加载默认值兜底。
- XML 合法性：`xml.etree.ElementTree` 全量校验，BAD_XML_COUNT=0。
- 产物清单：`evidence/vskill_6th/6th_xml_generated_manifest.tsv`；
  缺口报告：`evidence/vskill_6th/6th_xml_gap_report.txt`；
  原 114 空壳备份：`evidence/vskill_6th/114.img.xml.bak_pre6th`。

### 3) StatEffect 6转加载
- `gms-server/src/main/java/org/gms/client/SkillFactory.java:395` 分支由硬编码 `40000-40005` 改为 `Skill.isVSkill(id)`；
  `:408` INFO 加载日志、`:413/:416` WARN 缺口日志。
- `gms-server/src/main/java/org/gms/server/StatEffect.java:244` `loadVSkillEffectFromCommon` 保持 197 parseEval 机制
  （CaltechEval 支持 d()/log() 等6转公式，见 util/CaltechEval.java:101/182），无需改写即覆盖6转 common 字段。

### 4) 段数叠加链（getAttackCount(chr)/getMobCount(chr)）
- `StatEffect.java:1980` `getAttackCount(Character)`：职业特例 switch 照搬 197 MapleStatEffect:1892-1942
  （164101002/164111010/164111005-6/164121002/175111003；63111012 因 s9 无 63121044 buff 数据降级为无覆盖并注释）；
  `:2032` 197:1943 的 3220015 addcount；`:2033` VCore 加成扩展点。
- `StatEffect.java:2042` `getMobCount(Character)`：职业特例照搬 197:1970-1992；`:2057` VCore 扩展点。
- `:2061/:2071` 辅助方法对齐 197 MapleCharacter.getSkillEffect:3205-3218 / getEffectValue:3220-3226。
- `:2082/:2087` VCore 加成扩展点返回 0（s9 VCoreSkillEntry.java:24-46 无 attackCount/targetPlus 字段，
  197 PlayerStats:8112-8117 的 add_skill_attackCount map 无数据源 → 禁臆造）。
- **零回归守卫**：两个重载首行 `if (chr == null || !Skill.isVSkill(this.sourceid)) return base;`，
  非VSkill（全部老技能）直接返回原值。
- 接入点：AbstractDealDamageHandler.java:161/189/1165、CloseRangeDamageHandler.java:173、MagicDamageHandler.java:84。

### 5) 释放路由 + 特效包
- `SkillEffectHandler.java:87` 白名单外 VSkill 不再丢弃，调 `:105` `handleVSkillEffect`：
  `:112` 通用 skillEffect 广播（白名单老技能同款）、`:115` showEffect_SkillUse 广播、
  `:129` StatEffect.applyTo 应用 buff；`:108` INFO 释放日志、`:121/:126` WARN 异常日志。
- `PacketCreator.java:3917` `showEffect_SkillUse(chrId, skillId, playerLevel, skillLevel, direction)`：
  走 SHOW_FOREIGN_EFFECT + effectId=1（197 EffectOpcode.java:13 showSkillEffect），权威 197 EffectPacket:52-54。
- 冷却由 damage handler 既有链路（CloseRange:194/Magic:80/Ranged:242）处理，不重复加，避免双冷却。

### 6) 伤害/段数
- 伤害主链路 `AbstractDealDamageHandler.java:937` `calcDmgMax = calcDmgMax * effect.getDamage() / 100`
  已存在，VSkill effect 通过 loadVSkillEffectFromCommon 注入 damage（权威字段），无需改动。
- 段数上限校验 `:1165` 已改走 `getAttackCount(chr)`（含6转叠加链）。
- 空壳数值缺口：49个无权威源职业的 damage 走默认100/attackCount1/mobCount1，属框架兜底（见第5节）。

---

## 4. 零回归设计

1. 所有新增分支以 `Skill.isVSkill(id)` 守卫；老技能走原路径。
2. `getAttackCount(chr)/getMobCount(chr)` 非VSkill首行返回原 getter 值，老技能段数行为完全不变。
3. 无参 `getAttackCount()/getMobCount()` 全部保留（编译期回归已修复并验证）。
4. SkillFactory 仅在 `levelRoot==null && isVSkill(id)` 时走 common 公式，老技能 level/ 子树分支不变。
5. SkillEffectHandler 白名单21技能原 return 逻辑不变。

---

## 5. 未做到项及原因（证据化披露）

| 项 | 原因 | 影响 |
| --- | --- | --- |
| 49个职业6转真实数值 | TMS282 evidence 仅 114/1114 两个职业完整 XML；其余职业 damage/attackCount 等无权威源，**禁臆造** | 这些职业6转框架可用（Skill 对象/等级/释放/段数链），但伤害为默认100%、段数1、目标1、MP0、冷却0，需补权威WZ后生效 |
| VCore 攻击段数/目标数加成 | s9 VCoreSkillEntry 无 attackCount/targetPlus 字段，197 add_skill_attackCount map 无对应数据源 | 扩展点返回0，未来接入 TMS282 VCore 模板数据只需实现 `getVCoreAttackCountBonus/getVCoreMobCountBonus` |
| 召唤类6转技能逐段广播 | s9 SUMMON_ATTACK 用 SummonAttackEntry 单段结构，无 197 AttackPair 多段；且 s9 无通用 Summon 体系 | 未模拟召唤；6转召唤类技能只走释放广播+buff应用，不产生召唤兽攻击包 |
| 63111012 职业特例覆盖 | s9 无 63121044 buff 常量/数据（全库检索确认） | 该特例降级为无覆盖，保持基础段数，已注释 |
| 197 isVSkill 原口径外延 | 197 原版 isVSkill 不含6转（6转走 HexaMatrix 独立体系）；本次按用户授权把6转并入统一判定 | 6转 now 共享 VSkill 释放/段数/加载路径；这是超越197原口径的扩展，已全程标注 |

---

## 6. 真机未验声明

- 以上均为**源码 + WZ 配置证据**，mvn compile EXITCODE=0，XML 全量校验通过。
- **未做真机点测**：未启动服务端、未进游戏验证 6转技能图标/释放动画/伤害数值/客户端特效包解析。
- `showEffect_SkillUse` 的包结构按 197 + s9 showBuffEffect 5参重载推导，客户端实际解析需真机点测确认。
- 空壳49职业的6转技能是否会在客户端显示/报错，需补权威WZ后真机验证。
- 声明"已部署/已修复"前须核对 live 产物 SHA（用户硬要求）；本任务**未部署**，由 lead 统一处理。
