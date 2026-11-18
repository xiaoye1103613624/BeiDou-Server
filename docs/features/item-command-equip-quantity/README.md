# !item 命令生成装备传数量导致异常（闪退表象）修复 — 2026-11-17

## 现象

执行 `!item 1002357 3` 后服务端 `GeneralChatHandler` 报错，客户端出现假死/闪退表象：

```
java.lang.RuntimeException: Trying to create equip with non-one quantity
    at org.gms.client.inventory.manipulator.InventoryManipulator.addByIdInternal(InventoryManipulator.java:169)
    at org.gms.client.inventory.manipulator.InventoryManipulator.addById(InventoryManipulator.java:80)
    at org.gms.client.command.commands.gm2.ItemCommand.execute(ItemCommand.java:92)
    at org.gms.client.command.CommandsExecutor.handleInternal(CommandsExecutor.java:138)
    at org.gms.net.server.channel.handlers.GeneralChatHandler.handlePacket(GeneralChatHandler.java:55)
```

## 根因

`1002357` 是**装备类道具**。装备每件数量恒为 1，但 `ItemCommand` 把玩家传入的数量 `3` 直接透传给 `InventoryManipulator.addById`：

- `ItemCommand.java` 解析 `quantity = 1`（默认）或 `Short.parseShort(params[1])`；
- `InventoryManipulator.addByIdInternal` 的装备分支仅接受 `quantity == 1`，否则抛 `RuntimeException("Trying to create equip with non-one quantity")`。

调用链：`GeneralChatHandler:55` → `CommandsExecutor.handleInternal:138` → `ItemCommand.execute:92` → `addById:80` → `addByIdInternal:169`。

关于"客户端闪退"：该异常被 `Client.channelRead` 的 `catch (Throwable)` 兜住（`Client.java:225-229`），只记日志并 `enableActions()`（解除客户端假死），**不断连、不发畸形包**。因此它本身不会直接导致客户端进程崩溃，闪退表象是命令失败瞬间的假死/异常表现；若重启服务端后命令正常仍现闪退，则为独立客户端问题，需另取客户端崩溃日志排查。

## 改动清单

仅改 `gms-server/src/main/java/org/gms/client/command/commands/gm2/ItemCommand.java`：

- 新增 `import org.gms.client.inventory.InventoryType;`；
- `execute` 末尾按 `ItemConstants.getInventoryType(itemId)` 分流：
  - **装备（EQUIP）**：按 `quantity` 循环，每次以 `quantity=1` 调用 `addById` 生成一件；`addById` 返回 false（背包满，内部已发提示）即 `break`，避免刷屏；
  - **非装备**：维持原样，一次性 `addById(itemId, quantity, ...)`。

宠物分支（`ItemConstants.isPet`）逻辑不变，仍按其独立的天数/到期时间路径处理。

**i18n/配置/DB/WZ**：本次无新增面向人的文案（复用现有 `ItemCommand.message6`），无需改动 i18n、配置、数据库或 WZ 资源。

## 验证

- 编译：`mvn -o -pl gms-server compile -DskipTests`（JDK 21 + Maven 3.9.16 离线）→ `BUILD SUCCESS`，`MAVEN_EXIT=0`；
- 产物 class 时间戳刷新为 `2026/11/17 22:56:51`（`ItemCommand.class`，3246 字节），确认本次源码已实际编入；
- 无新增 lint 诊断。

## 待办（运维动作）

当前运行中的服务端进程仍加载旧 class/旧 jar，需**重启服务端**后修复才生效。重启涉及 Java 21 + MySQL 环境，属用户运维动作，本环境不盲杀进程。

重启后验证步骤：

1. GM 角色执行 `!item 1002357 3`；
2. 预期：背包新增 3 件该装备，服务端日志无 `Trying to create equip with non-one quantity` 异常；
3. 若客户端仍闪退：说明与命令异常无关，按独立客户端问题另取崩溃日志/dump 排查。

## 回滚

如需回滚，仅撤销 `ItemCommand.java` 的上述改动（移除 `InventoryType` import 与分流逻辑，恢复单次 `addById`）并重新编译即可；无 DB/schema/配置副作用。
