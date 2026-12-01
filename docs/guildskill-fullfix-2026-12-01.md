# 公会技能完整功能移植（197 TMS280 → s9，2026-12-01）

## 目标与决策
把 197 公会技能完整功能移植到 s9：真实技能模板、购买/激活/重置业务、DB持久化、私有协议入口。
用户拍板：**保留 s9 私有 opcode**（客户端不动）、**reset 按197实际行为**（清空全部+扣50000GP）、**全部一起做**。

## 权威证据（197 只读实读）
- `MapleGuild.java:1246-1269` purchaseSkill：getEffect(当前+1)、reqGuildLevel/maxLevel 校验、period<=0→timestamp=-1 否则 now+period*60000、广播。
- `MapleGuild.java:1197-1210` activateSkill：冷却/永久判定、timestamp 刷新、activator。
- `MapleGuild.java:1212-1228` resetSkill：清空全部 + 扣50000GP（源码构造未用的 newList 是疑似bug，按实际行为）。
- `MapleGuild.java:214/486-502` DB：SELECT + DELETE/INSERT 全量覆盖（changed_skills 脏标记）。
- `MapleGuildSkill.java:8-12` 5字段含 activator。
- **关键证伪**：197 购买不扣GP（全路径无 gainGP），s9 旧注释"GP消耗TODO"是误读。
- `wz/Skill.wz/9100.img.xml`（197明文XML，45技能节点，如 91000000 maxLevel=5/period=60/reqGuildLevel=-1+2*x）。

## 实现（9 文件）
| 文件 | 改动 |
|---|---|
| `wz/Skill.wz/9100.img.xml` | 从197导入（明文XML，45技能节点） |
| `client/SkillFactory.java` | 9100.img 结构特判（技能直接挂img根，无"skill"中间层）+ common分支放开9100段 |
| `server/StatEffect.java` | 加 period/reqGuildLevel/level 字段+getter；loadVSkillEffectFromCommon 从common公式求值 |
| `service/GuildSkillService.java` | 重写：GuildSkillInfo加activator；loadFromDb/flushToDb(JDBC,对齐197)；purchaseSkill按197(删GP TODO)；activateSkill/resetSkill新增；公会等级门槛降级说明 |
| `dao/entity/GuildskillsDO.java` | 新增实体（含activator） |
| `dao/mapper/GuildskillsMapper.java` | 新增Mapper |
| `db/migration/V1.11.40__guildskills_activator.sql` | 幂等加activator列（information_schema守卫） |
| `net/.../GuildSkillHandler.java` | 加mode=3激活/mode=4重置；删isGuildLeader收紧(197无此门槛)；成功后flushToDb；私有协议字段序不变(客户端不动) |
| `test/.../GuildSkillTemplateTest.java` | 模板加载单测（纯maven test无Spring上下文，按环境skip，加载链需真机启动验证） |

## 降级/口径（Plan已确认）
- **公会等级门槛**：197 getLevel()=calculateLevel()，s9 GuildsDO无level字段、无等价算法 → 跳过 reqGuildLevel 拦截，仅记日志；effect.getLevel()<=当前级 仍校验。
- **协议层**：保留 s9 私有 opcode 0x3790/3791/3792，LIST 字段序不变（activator 只落DB/内存不发包，客户端零改动）。activate/reset 复用 RESULT 回包 + mode=3/4。
- **reset GP扣减**：Guild.getGP()/gainGP(-50000)（公会属性，非角色）。
- **197激活未标脏**：s9 补 DIRTY 标记，避免到期时间丢库（修197坑）。

## 验证状态
- 服务端 `mvn -pl gms-server -am compile -DskipTests` **EXIT=0**（最终确认）。
- 单测 `GuildSkillTemplateTest` 在纯maven test下按环境skip（I18nUtil需Spring上下文），不算失败。
- 9100.img.xml 数据用 Python 校验：45技能节点、字段值正确。
- **真机未验**：未启动服务端、未发包、未点测。当前无运行中的服务端java进程（用户下次启动生效）。

## 真机复验清单（需启动服务端后）
1. 启动服务端（flyway 执行 V1.11.40 加 activator 列），观察日志无 9100 加载异常。
2. 进公会技能面板：列表显示 9100 段真实技能（非占位 91000001/91000002 两级）。
3. mode=1 购买技能 → 落库（guildskills 表有行）；mode=2 升级 → level 递增不超 maxLevel。
4. mode=3 激活（有 period 的技能）→ timestamp 刷新、activator 落库。
5. mode=4 重置 → 技能清空、公会GP -50000。
6. 重启服务端后技能列表仍在（DB持久化生效）。

## 诚实边界
- 公会等级门槛因 s9 无等价字段未实现拦截（Plan降级），如需严格门槛需先给 s9 公会加等级算法。
- 客户端未改（用户选保留私有协议），若客户端不发 mode=3/4 则激活/重置入口不可用（服务端逻辑已就绪）。
- 全部源码/WZ/DB脚本静态证据 + 编译，真机未验，不宣称已修复。
