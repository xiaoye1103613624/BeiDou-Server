# 图标资源多层缓存 + 强刷防护 — 最终实现逻辑

> 决策：1 年 immutable / 写接口需登录 / 强刷 5 分钟节流（2026-12-08 用户拍板）。
> 状态：源码+单测+构建通过；**未部署/未真机点测**，不宣称线上已生效。

## 一、业务目标与现状
图标不可变，目标：普通展示多次请求全走前端本地缓存（含浏览器内存/磁盘），服务端兜底防恶意强刷。
现状缺口（源码级证据）：
- [IconStaticConfig.java](../../gms-server/src/main/java/org/gms/config/IconStaticConfig.java) 原 `setCachePeriod(3600)` 仅 1h、无 immutable；
- [SpringSecurityConfig.java:75](../../gms-server/src/main/java/org/gms/config/SpringSecurityConfig.java) `/icon/**` 全 permitAll，任何脚本可 POST force 打服务端；
- [mapleStoryAPI.ts](../../gms-ui/src/utils/mapleStoryAPI.ts) 无 URL 解析缓存，12+ 展示页各自重复归一化。

## 二、实现（按文件）
| 文件 | 改动 |
|---|---|
| `config/IconStaticConfig.java` | 三个静态 handler（game-assets/icons/item-icons）统一 `CacheControl.maxAge(365,DAYS).cachePublic().immutable()`，替代 1h setCachePeriod |
| `config/SpringSecurityConfig.java` | `/game-assets/**` 保持 permitAll（img 无法带 JWT）；`/icon/**` 拆分：`resolve/**` 与 `info` permitAll，`/icon/v1/cache` 落 `anyRequest().authenticated()` 需登录 |
| `service/IconForceThrottle.java`（新增） | 内存节流：同 (cat,id) force 5 分钟仅放行一次；key>4096 顺带清理过期项 |
| `service/AssetService.java` | 注入 IconForceThrottle；`cacheOne` 的 force 分支前置节流，被拒时返回本地已有或 `throttled` 空结果，不触发提图/CDN |
| `utils/mapleStoryAPI.ts` | ① `getLocalIconUrl(category,id,cacheKey?)` 支持 `?v=`；② 全局 `iconVersion` + `bumpIconVersion()`；③ `getIconUrl` 第 5 参 cacheKey 且自动带全局版本，本地/DB 持久路径均追加 `?v=`；④ `resolvedUrlCache`（Map cap 5000 FIFO）+ `invalidateResolvedUrlCache()`，落盘成功后失效该 key |
| `views/client/assetHub/index.vue` | 强制刷新任务成功后 `bumpIconVersion()`（仅 force=true），所有展示页图标 URL 变化绕过 immutable；补齐缺失不 bump |

## 三、闭环与预留
- 闭环：静态 1 年 immutable + 前端 URL 解析缓存 + 强刷版本化 + 写接口鉴权 + force 5min 节流。
- 关键不变量：**内容变则 URL 变**——assetHub 强刷 bump 全局版本，`/game-assets/**` 路径加 `?v=N`；DB 持久 URL 同样追加。普通展示 URL 稳定，长期走缓存。
- 未触碰：图标数据、DB 结构、玩法、已提交的 27682 图标文件。
- 安全：未登录用户的 `scheduleIconCache` 会 POST 401，被前端 catch 静默吞掉（符合防恶意）；已登录管理端功能不受影响。

## 四、验证
- `IconForceThrottleTest`：Tests run 2, Failures 0, Errors 0, Skipped 0（同 key 5min 内拒绝、大小写归一、不同 key 独立）。
- `mvn -q -pl gms-server -am -DskipTests package` → EXIT=0。
- `npx vue-tsc --noEmit` → EXIT=0（含自查修正：DB 持久本地 URL 也追加 `?v=` 后复验通过）。

## 五、真机验收声明
**未部署、未点测**。上线需验证：
1. 普通浏览各列表：同一图标仅首次请求 `/game-assets/...`（响应头 `Cache-Control: public, max-age=31536000, immutable`），滚动/重进不发请求；
2. 未登录脚本 POST `/icon/v1/cache` 返回 401；已登录可正常补齐；
3. 同 (cat,id) 5 分钟内连续 force，第二次返回 `throttled`；
4. assetHub 强制刷新后所有页图标 URL 带 `?v=N` 且显示新图。
登录器可能回滚 jar，部署后须实时核对 live SHA 再下"已生效"结论。

## 六、回滚
各文件独立；S1/S2 服务端配置可单独回退；S3 节流可单独回退；S4/S5 前端可单独回退。
