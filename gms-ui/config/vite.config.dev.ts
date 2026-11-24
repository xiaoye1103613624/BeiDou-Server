import { mergeConfig } from 'vite';
import baseConfig from './vite.config.base';

export default mergeConfig(
  {
    mode: 'development',
    server: {
      open: false,
      fs: {
        strict: true,
      },
    },
    // 已关闭开发期 eslint / prettier 检查：
    // 原 vite-plugin-eslint 会在启动和每次热更新时执行 eslint（含 prettier/prettier 规则），
    // 报错会打断页面。此处不再引入该插件；如需恢复，重新 import 并放回 plugins 数组即可。
  },
  baseConfig
);
