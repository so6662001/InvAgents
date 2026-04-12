import { createRouter, createWebHistory } from 'vue-router'
import { getToken, hasPerm } from '@/utils/auth'
import { trackPageView, updatePageDuration } from '@/utils/tracker'

const routes = [
  { path: '/login', component: () => import('@/views/login/Index.vue'), meta: { public: true } },
  { path: '/wx-callback', redirect: to => ({ path: '/login', query: { code: to.query.code, state: to.query.state } }) },
  { path: '/', redirect: '/risk-control' },
  { path: '/risk-control', component: () => import('@/views/riskcontrol/Index.vue'), meta: { perm: 'risk:view' } },
  { path: '/dashboard', component: () => import('@/views/dashboard/Index.vue'), meta: { perm: 'inventory:view' } },
  { path: '/inventory', component: () => import('@/views/inventory/Index.vue'), meta: { perm: 'inventory:view' } },
  { path: '/backlog', component: () => import('@/views/inventory/Backlog.vue'), meta: { perm: 'inventory:backlog' } },
  { path: '/slow-moving', component: () => import('@/views/inventory/SlowMoving.vue'), meta: { perm: 'inventory:slow' } },
  { path: '/shortage', component: () => import('@/views/inventory/Shortage.vue'), meta: { perm: 'inventory:shortage' } },
  { path: '/safety-stock', component: () => import('@/views/safety/Index.vue'), meta: { perm: 'safety:view' } },
  { path: '/location', component: () => import('@/views/location/Index.vue'), meta: { perm: 'warehouse:view' } },
  { path: '/replenish', component: () => import('@/views/replenish/Index.vue'), meta: { perm: 'replenish:view' } },
  { path: '/requisition', component: () => import('@/views/requisition/Index.vue'), meta: { perm: 'requisition:view' } },
  { path: '/alerts', component: () => import('@/views/alert/Index.vue'), meta: { perm: 'alert:view' } },
  { path: '/quick-price', component: () => import('@/views/quickPrice/Index.vue'), meta: { perm: 'quickprice:view' } },
  { path: '/procurement', component: () => import('@/views/procurement/Index.vue'), meta: { perm: 'procurement:view' } },
  { path: '/supplier', component: () => import('@/views/supplier/Index.vue'), meta: { perm: 'supplier:view' } },
  { path: '/supplier-price', component: () => import('@/views/supplierPrice/Index.vue'), meta: { perm: 'supplier:price_view' } },
  { path: '/supplier-inventory', component: () => import('@/views/supplierInventory/Index.vue'), meta: { perm: 'supplier:inv_view' } },
  { path: '/rebate', component: () => import('@/views/rebate/Index.vue'), meta: { perm: 'supplier:rebate' } },
  { path: '/vehicle', component: () => import('@/views/vehicle/Index.vue'), meta: { perm: 'vehicle:view' } },
  { path: '/loading-plan', component: () => import('@/views/loadingPlan/Index.vue'), meta: { perm: 'loading:view' } },
  { path: '/learning', component: () => import('@/views/learning/Index.vue'), meta: { perm: 'learning:view' } },
  { path: '/price-matrix', component: () => import('@/views/priceMatrix/Index.vue'), meta: { perm: 'matrix:view' } },
  { path: '/market', component: () => import('@/views/market/Index.vue'), meta: { perm: 'market:view' } },
  { path: '/product', component: () => import('@/views/product/Index.vue'), meta: { perm: 'product:view' } },
  { path: '/warehouse-manage', component: () => import('@/views/warehouse/Index.vue'), meta: { perm: 'warehouse:view' } },
  { path: '/shipping', component: () => import('@/views/shipping/Index.vue'), meta: { perm: 'route:view' } },
  { path: '/tenant', component: () => import('@/views/tenant/Index.vue'), meta: { perm: 'tenant:view' } },
  { path: '/sync', component: () => import('@/views/sync/Index.vue'), meta: { perm: 'sync:view' } },
  { path: '/analytics', component: () => import('@/views/analytics/Index.vue'), meta: { perm: 'analytics:view' } },
  { path: '/calculator', component: () => import('@/views/calculator/Index.vue'), meta: { public: true } },
  { path: '/cases', component: () => import('@/views/cases/Index.vue'), meta: { public: true } },
  { path: '/messages', component: () => import('@/views/messages/Index.vue') },
  { path: '/viral', component: () => import('@/views/viral/Index.vue') },
  { path: '/users', component: () => import('@/views/users/Index.vue'), meta: { perm: 'tenant:view' } },
  { path: '/:pathMatch(.*)*', component: () => import('@/views/error/NotFound.vue'), meta: { public: true } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

let lastPath = ''
let lastEnterTime = 0

router.beforeEach((to, from, next) => {
  // Track previous page duration
  if (lastPath && lastEnterTime) {
    updatePageDuration(lastPath, Math.round((Date.now() - lastEnterTime) / 1000))
  }

  // Auth check
  if (!to.meta.public && !getToken()) {
    return next('/login')
  }

  // Permission check
  if (to.meta.perm && !hasPerm(to.meta.perm)) {
    return next('/') // Redirect to home if no permission
  }

  next()
})

router.afterEach((to, from) => {
  lastPath = to.path
  lastEnterTime = Date.now()
  trackPageView(to.path, to.meta.title || to.path, from.path)
})

export default router
