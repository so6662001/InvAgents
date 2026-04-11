import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/risk-control' },
  { path: '/risk-control', component: () => import('@/views/riskcontrol/Index.vue') },
  { path: '/dashboard', component: () => import('@/views/dashboard/Index.vue') },
  { path: '/inventory', component: () => import('@/views/inventory/Index.vue') },
  { path: '/backlog', component: () => import('@/views/inventory/Backlog.vue') },
  { path: '/slow-moving', component: () => import('@/views/inventory/SlowMoving.vue') },
  { path: '/shortage', component: () => import('@/views/inventory/Shortage.vue') },
  { path: '/safety-stock', component: () => import('@/views/safety/Index.vue') },
  { path: '/location', component: () => import('@/views/location/Index.vue') },
  { path: '/alerts', component: () => import('@/views/alert/Index.vue') },
  { path: '/replenish', component: () => import('@/views/replenish/Index.vue') },
  { path: '/requisition', component: () => import('@/views/requisition/Index.vue') },
  { path: '/market', component: () => import('@/views/market/Index.vue') },
  { path: '/shipping', component: () => import('@/views/shipping/Index.vue') },
  { path: '/product', component: () => import('@/views/product/Index.vue') },
  { path: '/warehouse-manage', component: () => import('@/views/warehouse/Index.vue') },
  { path: '/tenant', component: () => import('@/views/tenant/Index.vue') },
  { path: '/sync', component: () => import('@/views/sync/Index.vue') },
  { path: '/supplier', component: () => import('@/views/supplier/Index.vue') },
  { path: '/supplier-price', component: () => import('@/views/supplierPrice/Index.vue') },
  { path: '/supplier-inventory', component: () => import('@/views/supplierInventory/Index.vue') },
  { path: '/rebate', component: () => import('@/views/rebate/Index.vue') },
  { path: '/vehicle', component: () => import('@/views/vehicle/Index.vue') },
  { path: '/loading-plan', component: () => import('@/views/loadingPlan/Index.vue') },
  { path: '/learning', component: () => import('@/views/learning/Index.vue') },
  { path: '/quick-price', component: () => import('@/views/quickPrice/Index.vue') },
  { path: '/procurement', component: () => import('@/views/procurement/Index.vue') },
  { path: '/price-matrix', component: () => import('@/views/priceMatrix/Index.vue') },
  { path: '/:pathMatch(.*)*', component: () => import('@/views/error/NotFound.vue') }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
