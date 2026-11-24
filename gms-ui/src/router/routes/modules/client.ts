import { DEFAULT_LAYOUT } from '../base';
import { AppRouteRecordRaw } from '../types';

/**
 * 客户端菜单（menu.client）：读写/同步/校验客户端 Data 的管理端功能挂在此分组。
 * 与 S10 保持一致：新商城客户端同步、客户端路径、游戏资源中心。
 */
const CLIENT: AppRouteRecordRaw = {
  path: '/client',
  name: 'client',
  component: DEFAULT_LAYOUT,
  meta: {
    locale: 'menu.client',
    requiresAuth: true,
    icon: 'icon-storage',
    order: 7,
  },
  children: [
    {
      path: 'path',
      name: 'ClientPath',
      component: () => import('@/views/client/path/index.vue'),
      meta: {
        locale: 'menu.client.path',
        requiresAuth: true,
        roles: ['admin', 'operator'],
      },
    },
    {
      path: 'windowCashShopSync',
      name: 'ClientWindowCashShopSync',
      component: () => import('@/views/client/windowCashShopSync/index.vue'),
      meta: {
        locale: 'menu.client.windowCashShopSync',
        requiresAuth: true,
        roles: ['admin', 'operator'],
      },
    },
    {
      path: 'assetHub',
      name: 'ClientAssetHub',
      component: () => import('@/views/client/assetHub/index.vue'),
      meta: {
        locale: 'menu.client.assetHub',
        requiresAuth: true,
        roles: ['admin', 'operator'],
      },
    },
    {
      path: 'skillScheme',
      name: 'ClientSkillScheme',
      component: () => import('@/views/client/skillScheme/index.vue'),
      meta: {
        locale: 'menu.client.skillScheme',
        requiresAuth: true,
        roles: ['admin', 'operator'],
      },
    },
  ],
};

export default CLIENT;
