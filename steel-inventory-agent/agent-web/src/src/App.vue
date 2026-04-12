<template>
  <div class="app-container" :class="{ 'is-mobile': isMobile }">
    <GuideTour />
    <PageTooltip />
    <HelpPanel />
    <AgreementConsent />
    <!-- PC端布局 -->
    <template v-if="!isMobile">
      <el-container class="full-height">
        <el-aside width="220px" class="sidebar">
          <div class="logo">
            <el-icon size="24"><DataAnalysis /></el-icon>
            <span>库存智能体</span>
          </div>
          <el-menu
            :default-active="currentRoute"
            router
            background-color="#1d1e2c"
            text-color="#a3a6b4"
            active-text-color="#409eff"
          >
            <el-menu-item index="/risk-control" v-if="hp('risk:view')">
              <el-icon><DataAnalysis /></el-icon>
              <span>风控中心</span>
            </el-menu-item>
            <el-menu-item index="/dashboard" v-if="hp('inventory:view')">
              <el-icon><DataBoard /></el-icon>
              <span>库存看板</span>
            </el-menu-item>
            <el-menu-item index="/inventory" v-if="hp('inventory:view')">
              <el-icon><Box /></el-icon>
              <span>库存总览</span>
            </el-menu-item>
            <el-menu-item index="/backlog" v-if="hp('inventory:backlog')">
              <el-icon><Clock /></el-icon>
              <span>积压管理</span>
            </el-menu-item>
            <el-menu-item index="/slow-moving" v-if="hp('inventory:slow')">
              <el-icon><TrendCharts /></el-icon>
              <span>滞销管理</span>
            </el-menu-item>
            <el-menu-item index="/shortage" v-if="hp('inventory:shortage')">
              <el-icon><WarningFilled /></el-icon>
              <span>缺货管理</span>
            </el-menu-item>
            <el-menu-item index="/safety-stock" v-if="hp('safety:view')">
              <el-icon><Aim /></el-icon>
              <span>安全库存</span>
            </el-menu-item>
            <el-menu-item index="/location" v-if="hp('warehouse:view')">
              <el-icon><MapLocation /></el-icon>
              <span>库位优化</span>
            </el-menu-item>
            <el-menu-item index="/replenish" v-if="hp('replenish:view')">
              <el-icon><ShoppingCart /></el-icon>
              <span>智能补货</span>
            </el-menu-item>
            <el-menu-item index="/requisition" v-if="hp('requisition:view')">
              <el-icon><Document /></el-icon>
              <span>请购单</span>
            </el-menu-item>
            <el-menu-item index="/alerts" v-if="hp('alert:view')">
              <el-icon><Bell /></el-icon>
              <span>预警中心</span>
            </el-menu-item>
            <el-menu-item index="/messages" v-if="isLoggedIn">
              <el-icon><ChatDotRound /></el-icon>
              <span>消息中心</span>
            </el-menu-item>
            <el-menu-item index="/cases">
              <el-icon><Trophy /></el-icon>
              <span>案例中心</span>
            </el-menu-item>
            <el-menu-item index="/viral">
              <el-icon><Share /></el-icon>
              <span>裂变中心</span>
            </el-menu-item>
            <el-menu-item index="/calculator">
              <el-icon><Coin /></el-icon>
              <span>算账工具</span>
            </el-menu-item>
            <el-menu-item index="/quick-price" v-if="hp('quickprice:view')">
              <el-icon><Search /></el-icon>
              <span>快速查价</span>
            </el-menu-item>
            <el-sub-menu index="procurement-group" v-if="hp('procurement:view') || hp('supplier:view')">
              <template #title>
                <el-icon><Goods /></el-icon>
                <span>采购配货</span>
              </template>
              <el-menu-item index="/procurement">综合比价</el-menu-item>
              <el-menu-item index="/supplier">供应商档案</el-menu-item>
              <el-menu-item index="/supplier-price">供应商报价</el-menu-item>
              <el-menu-item index="/supplier-inventory">供应商库存</el-menu-item>
              <el-menu-item index="/rebate">返利政策</el-menu-item>
              <el-menu-item index="/vehicle">车辆配置</el-menu-item>
              <el-menu-item index="/loading-plan">装车计划</el-menu-item>
              <el-menu-item index="/price-matrix">价格矩阵</el-menu-item>
              <el-menu-item index="/learning">自学习数据</el-menu-item>
            </el-sub-menu>
            <el-menu-item index="/market" v-if="hp('market:view')">
              <el-icon><TrendCharts /></el-icon>
              <span>市场报价</span>
            </el-menu-item>
            <el-sub-menu index="settings" v-if="hp('product:view') || hp('tenant:view') || hp('analytics:view')">
              <template #title>
                <el-icon><Setting /></el-icon>
                <span>系统设置</span>
              </template>
              <el-menu-item index="/product">商品管理</el-menu-item>
              <el-menu-item index="/warehouse-manage">仓库库位</el-menu-item>
              <el-menu-item index="/shipping">运输路线</el-menu-item>
              <el-menu-item index="/tenant">企业管理</el-menu-item>
              <el-menu-item index="/sync">ERP同步</el-menu-item>
              <el-menu-item index="/users">用户管理</el-menu-item>
              <el-menu-item index="/analytics">行为分析</el-menu-item>
            </el-sub-menu>
          </el-menu>
        </el-aside>
        <el-container>
          <el-header class="header">
            <div class="header-left">
              <el-breadcrumb separator="/">
                <el-breadcrumb-item>首页</el-breadcrumb-item>
                <el-breadcrumb-item>{{ routeTitle }}</el-breadcrumb-item>
              </el-breadcrumb>
            </div>
            <div class="header-right">
              <el-badge :value="alertCount" :max="99" class="alert-badge">
                <el-icon size="20" @click="$router.push('/alerts')"><Bell /></el-icon>
              </el-badge>
              <el-dropdown>
                <span class="user-info">
                  <el-avatar :size="32">管</el-avatar>
                  <span>管理员</span>
                </span>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item>系统设置</el-dropdown-item>
                    <el-dropdown-item>退出登录</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </el-header>
          <el-main class="main-content">
            <router-view />
          </el-main>
        </el-container>
      </el-container>
    </template>

    <!-- H5移动端布局 -->
    <template v-else>
      <div class="mobile-container">
        <div class="mobile-header">
          <span class="mobile-title">库存智能体</span>
          <el-badge :value="alertCount" :max="99">
            <el-icon size="20" @click="$router.push('/alerts')"><Bell /></el-icon>
          </el-badge>
        </div>
        <div class="mobile-content">
          <router-view />
        </div>
        <div class="mobile-tabbar">
          <div
            v-for="tab in mobileTabs"
            :key="tab.path"
            class="tab-item"
            :class="{ active: currentRoute === tab.path }"
            @click="$router.push(tab.path)"
          >
            <el-icon size="22"><component :is="tab.icon" /></el-icon>
            <span>{{ tab.label }}</span>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import GuideTour from '@/components/GuideTour.vue'
import PageTooltip from '@/components/PageTooltip.vue'
import HelpPanel from '@/components/HelpPanel.vue'
import AgreementConsent from '@/components/AgreementConsent.vue'
import { hasPerm, getToken } from '@/utils/auth'

const route = useRoute()
const windowWidth = ref(window.innerWidth)
const alertCount = ref(0)

const isMobile = computed(() => windowWidth.value < 768)
const currentRoute = computed(() => route.path)
const isLoggedIn = computed(() => !!getToken())
const hp = (perm) => hasPerm(perm)

const routeTitles = {
  '/risk-control': '风控中心',
  '/dashboard': '库存看板',
  '/inventory': '库存总览',
  '/backlog': '积压管理',
  '/slow-moving': '滞销管理',
  '/shortage': '缺货管理',
  '/safety-stock': '安全库存',
  '/location': '库位优化',
  '/alerts': '预警中心',
  '/replenish': '智能补货',
  '/requisition': '请购单',
  '/quick-price': '快速查价',
  '/procurement': '综合比价',
  '/supplier': '供应商档案',
  '/supplier-price': '供应商报价',
  '/supplier-inventory': '供应商库存',
  '/rebate': '返利政策',
  '/vehicle': '车辆配置',
  '/loading-plan': '装车计划',
  '/price-matrix': '价格矩阵',
  '/learning': '自学习数据',
  '/market': '市场报价',
  '/product': '商品管理',
  '/warehouse-manage': '仓库库位',
  '/shipping': '运输路线',
  '/tenant': '企业管理',
  '/sync': 'ERP同步',
  '/users': '用户管理',
  '/analytics': '行为分析',
  '/login': '登录',
  '/calculator': '算账工具',
  '/cases': '案例中心',
  '/messages': '消息中心',
  '/viral': '裂变中心'
}
const routeTitle = computed(() => routeTitles[route.path] || '首页')

const mobileTabs = [
  { path: '/risk-control', label: '风控', icon: 'DataAnalysis' },
  { path: '/inventory', label: '库存', icon: 'Box' },
  { path: '/replenish', label: '补货', icon: 'ShoppingCart' },
  { path: '/alerts', label: '预警', icon: 'Bell' }
]

const handleResize = () => { windowWidth.value = window.innerWidth }
onMounted(() => window.addEventListener('resize', handleResize))
onUnmounted(() => window.removeEventListener('resize', handleResize))
</script>

<style lang="scss" scoped>
.full-height { height: 100vh; }

.sidebar {
  background: #1d1e2c;
  overflow-y: auto;
  .logo {
    height: 60px;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    color: #fff;
    font-size: 18px;
    font-weight: 600;
    border-bottom: 1px solid #2d2e3c;
  }
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #e8e8e8;
  background: #fff;
  .header-right {
    display: flex;
    align-items: center;
    gap: 20px;
    .alert-badge { cursor: pointer; }
    .user-info {
      display: flex;
      align-items: center;
      gap: 8px;
      cursor: pointer;
    }
  }
}

.main-content {
  background: #f5f7fa;
  overflow-y: auto;
}

.mobile-container {
  display: flex;
  flex-direction: column;
  height: 100vh;
  .mobile-header {
    height: 48px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 16px;
    background: #409eff;
    color: #fff;
    .mobile-title { font-size: 17px; font-weight: 600; }
  }
  .mobile-content {
    flex: 1;
    overflow-y: auto;
    background: #f5f7fa;
    padding: 12px;
  }
  .mobile-tabbar {
    display: flex;
    height: 56px;
    background: #fff;
    border-top: 1px solid #e8e8e8;
    .tab-item {
      flex: 1;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 2px;
      font-size: 11px;
      color: #999;
      &.active { color: #409eff; }
    }
  }
}
</style>
