# weather/v1/apply 报 415 修复（2026-11-23）

## 报错
`POST http://localhost:8686/weather/v1/apply` →
`org.springframework.web.HttpMediaTypeNotSupportedException: Content-Type 'application/x-www-form-urlencoded;charset=UTF-8' is not supported`

## 根因（行号级）
- 前端 `gms-ui/src/api/weather.ts:121-128` `applyWeather` 与 `:202-212` `setOverride` 自定义了 `transformRequest`，把 body 变成 JSON 字符串。
- axios 0.24：`node_modules/axios/lib/defaults.js:8` 默认 `Content-Type: application/x-www-form-urlencoded`；设置 JSON header 的逻辑（`:74-75`）本身就在**默认 transformRequest** 里。一旦自定义 `transformRequest` 覆盖它，这段不再执行 → header 停在 form-urlencoded → Spring `@RequestBody Map` 无对应 converter → 415。
- 后端 `org.gms.controller.WeatherController#apply`（`WeatherController.java:34-38`）用 `@RequestBody(required=false) Map`，未写 consumes（能收 JSON），**后端无问题，无需改**。
- 附带 bug：拦截器 `src/api/interceptor.ts:41-45` 先把 `config.data` 包成 `{requestId,data:params}`；request 拦截器先于 transformRequest 执行（`Axios.js:63,81,88`），故 transformRequest 收到的 `data` 是包装对象，原代码 `...data` 展开的是 `{requestId,data}` —— 后端顶层读 `sky/time`（`WeatherAdminService.java:112-113`）读不到，参数全丢。

## 修复（一处链路两处 bug，一次性）
`gms-ui/src/api/weather.ts`：
1. `applyWeather` / `setOverride` 的 axios config 加 `headers: {'Content-Type': 'application/json'}` —— 修 415。
2. `transformRequest` 改为从 `wrapped.data ? wrapped.data : wrapped` 取回原始参数再展开 —— 修参数丢失（兼容包装/未包装两种形态）。

## 验证（实测，非「应该没问题」）
- 用 `/auth/v1/login` 取真实 JWT 后 curl：
  - JSON POST `/weather/v1/apply` `{"time":"day","sky":"clear","snap":true}` → HTTP 200，`skyName=clear/晴朗`，等价指令 `!weather 12:00 clear` —— 参数正确解析。
  - form-urlencoded POST → code 40001「当前请求方法不支持」（旧失败路径）—— 反证修复必要。
  - 已恢复 `auto:true`，未留测试状态。
- 类型检查 `npx vue-tsc --noEmit`：`src/views/game/file/index.vue` 有既存 monaco 类型报错（TS2339，与本次无关）。
- 构建 `npx vite build --config ./config/vite.config.prod.ts` → BUILD_EXIT=0，`dist/index.html` 15:49 更新；产物 `dist/assets/index.0327586c.js` 含 `Content-Type":"application/json"` 与修复后的 requestId 逻辑。
- 前端当前由 Vite dev server（8787，PID 42928）托管，改 src 后 HMR 生效，刷新浏览器即可复测；prod 部署把新 dist 拷入 `gms-server/src/main/resources/static/`。

## 状态
真机浏览器复测待用户执行（刷新 8787 页面 → 点「应用天气」）。
