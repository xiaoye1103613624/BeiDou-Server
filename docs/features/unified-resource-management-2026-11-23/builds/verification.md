# 构建与验证证据（2026-11-23）

## 后端
```
$ mvn -o -pl gms-server compile
[INFO] BUILD SUCCESS

$ mvn -o -pl gms-server test
Tests run: 全部通过（含 ResourceCatalogTest 4/4）
Exit 0

$ mvn -o -pl gms-server -Dtest=ResourceCatalogTest test
allItemSubTypesCollapseToOneCanonicalType  PASS
describeExposesSharedBusinessRefs          PASS
businessViewGroupsByCanonicalTypeNotByBusiness PASS
unknownFallsBackToItemAndIsCaseInsensitive PASS
```

编译产物（2026-11-23 14:12）：
- target/classes/org/gms/server/resource/ResourceCatalog.class
- target/classes/org/gms/service/ResourceManageService.class
- target/classes/org/gms/service/ClientDataSyncService.class
- target/classes/org/gms/controller/ResourceController.class
- WCSS.class 常量池已无「未开放客户端 Data 扫描 / skipped on S9」桩字符串

## 前端
```
$ npm run type:check
src/views/client/assetHub/index.vue  -> 0 errors (修复了 a-form 缺 :model)
src/views/game/file/index.vue:110,114,116 -> 3 处既有 monaco 类型错误（未触碰，非本次引入）

$ npx vite build --config ./config/vite.config.prod.ts
Exit 0  (bundle 完成，含 assetHub / skillScheme / resource api)
```

## 未验收（如实声明）
- 真机点击「新商城客户端同步」未做：当前后端 PID 20076 仍加载旧 classes；
  需用户重启服务端后实测，并核对日志出现 `[resource] syncFromClientData start/done`。
- 带 JWT 的 `/resource/v1/*` 与 `/windowCashShop/v1/syncFromClientData` 实时调用未做（裸调返回 401）。
