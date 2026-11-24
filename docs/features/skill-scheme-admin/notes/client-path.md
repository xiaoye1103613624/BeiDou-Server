# 客户端路径记录

- 当前配对客户端源码：`E:\project\MapleStory-Client`
- live 客户端目录（历史记录，来自 MEMORY.md）：`E:\MXD\BeiDou-Client-xy`
- 当前服务端：`E:\project\BeiDou-Server_s9`（`ServerManager` + Flyway）
- 全局 Client Data 路径：由 `ClientDataPath`（`window_cashshop_client_data_path` game_config）统一管理，P0 已从 S10 移植到 s9；技改「选目录导入」复用同一配置。

## 资源门禁
- WZ/IMG/XML 读取一律优先 orange-wz MCP（AGENTS.md 硬门禁）；服务端运行时不裸读客户端 img/wz/nx。
- 跨客户端迁移必须显式 `batch_convert_key` + probe，禁止裸拷（AGENTS.md §3.1）。
