import type { AppRouteRecordRaw } from '/@/router/types';
import { LAYOUT } from '/@/router/constant';

export const AI_ROUTE: AppRouteRecordRaw = {
  path: '',
  name: 'ai-parent',
  component: LAYOUT,
  meta: {
    title: 'ai',
  },
  children: [
    {
      path: '/ai',
      name: 'ai',
      component: () => import('/@/views/dashboard/ai/index.vue'),
      meta: {
        title: 'AI助手',
      },
    },
  ],
};

export const ASSISTANT_ROUTE: AppRouteRecordRaw = {
  path: '',
  name: 'assistant-parent',
  component: LAYOUT,
  meta: {
    title: '智能助手',
  },
  children: [
    {
      path: '/assistant',
      name: 'WmsAssistant',
      component: () => import('/@/views/assistant/index.vue'),
      meta: {
        title: '智能问数与运营助手',
        ignoreAuth: false,
      },
    },
  ],
};

export const staticRoutesList = [AI_ROUTE, ASSISTANT_ROUTE];
