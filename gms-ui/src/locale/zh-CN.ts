import config from '@/views/game/config/locale/zh-CN';
import drop from '@/views/game/drop/locale/zh-CN';
import cashShop from '@/views/game/cashShop/locale/zh-CN';
import windowCashShop from '@/views/game/windowCashShop/locale/zh-CN';
import npcShop from '@/views/game/npcShop/locale/zh-CN';
import gachapon from '@/views/game/gachapon/locale/zh-CN';
import commandInfo from '@/views/game/commandInfo/locale/zh-CN';
import workplace from '@/views/dashboard/workplace/locale/zh-CN';
import informationSearch from '@/views/dashboard/informationSearch/locale/zh-CN';
import account from '@/views/account/locale/zh-CN';
import login from '@/views/login/locale/zh-CN';
import inventory from '@/views/game/inventory/locale/zh-CN';
import autoban from '@/views/game/autoban/locale/zh-CN';
import weather from '@/views/game/weather/locale/zh-CN';
import weatherElement from '@/views/game/weatherElement/locale/zh-CN';
import witchForest from '@/views/game/witchForest/locale/zh-CN';
import breakthroughStone from '@/views/game/breakthroughStone/locale/zh-CN';
import dailyCheckinConfig from '@/views/game/dailyCheckinConfig/locale/zh-CN';
import dailyGiftConfig from '@/views/game/dailyGiftConfig/locale/zh-CN';
import lowCodeScript from '@/views/game/lowCodeScript/locale/zh-CN';
import sideMenu from '@/views/game/sideMenu/locale/zh-CN';
import clientPath from '@/views/client/path/locale/zh-CN';
import clientWindowCashShopSync from '@/views/client/windowCashShopSync/locale/zh-CN';
import clientAssetHub from '@/views/client/assetHub/locale/zh-CN';
import baseConfig from './zh-CN/base';

export default {
  // 左侧菜单
  'menu.dashboard': '仪表盘',
  'menu.dashboard.workplace': '工作台',
  'menu.dashboard.informationSearch': '资料查询',
  'menu.game': '游戏管理',
  'menu.game.config': '参数管理',
  'menu.game.sideMenu': '侧栏菜单',
  'menu.game.npcShop': 'NPC商店',
  'menu.game.cashShop': '商城管理',
  'menu.game.windowCashShop': '新商城数据',
  'menu.client': '客户端',
  'menu.client.path': '客户端路径',
  'menu.client.windowCashShopSync': '新商城客户端同步',
  'menu.client.assetHub': '游戏资源中心',
  'menu.client.skillScheme': '技改方案',
  'clientSkillScheme.desc': '第一版为客户端版本（只读），只能复制后修改；所有差异与覆盖均只对客户端版本。',
  'clientSkillScheme.hint': '技能图标来自资源中心（/static/game-assets/skill/{id}.png），缺失时显示灰占位。',
  'clientSkillScheme.schemes': '方案列表',
  'clientSkillScheme.skillTree': '技能树',
  'clientSkillScheme.empty': '请选择方案和技能',
  'menu.game.drop': '怪物爆率',
  'menu.game.drop.global': '全局爆率',
  'menu.game.inventory': '背包管理',
  'menu.game.gachapon': '百宝箱',
  'menu.game.command': 'GM指令',
  'menu.game.file': '文件管理',
  'menu.game.lowCodeScript': '低代码脚本',
  'menu.game.autoban': '自动封禁',
  'menu.account': '玩家管理',
  'menu.account.list': '账户列表',
  'menu.account.player': '玩家管理',
  'menu.arco': 'UI 开发文档',
  'menu.beiDou': '关于北斗',
  // 提示信息
  'message.success': '操作成功',
  'message.switch.success': '切换为中文',
  'message.login.success': '欢迎使用',
  'message.logout.success': '登出成功',
  // 设置
  'settings.language': '语言',
  'settings.switch.toDark': '点击切换为暗黑模式',
  'settings.switch.toLight': '点击切换为明亮模式',
  'settings.screen.toFull': '点击切换全屏模式',
  'settings.screen.toExit': '点击退出全屏模式',
  'settings.userCenter': '用户中心',
  'settings.userSettings': '用户设置',
  'settings.logout': '退出登录',
  'settings.version': '版本',
  ...baseConfig, // 基本配置（示范如何外部导入）
  ...clientPath,
  ...clientWindowCashShopSync,
  ...clientAssetHub,
  ...windowCashShop,
  ...workplace,
  ...login,
  ...account,
  ...npcShop,
  ...cashShop,
  ...drop,
  ...gachapon,
  ...commandInfo,
  ...informationSearch,
  ...inventory,
  ...config,
  ...autoban,
  ...weather,
  ...witchForest,
  ...breakthroughStone,
  ...dailyCheckinConfig,
  ...dailyGiftConfig,
  ...weatherElement,
  ...lowCodeScript,
  ...sideMenu,
};
