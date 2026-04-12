const GUIDE_KEY = 'steel_guide'

function getGuideState() {
  const s = localStorage.getItem(GUIDE_KEY)
  return s ? JSON.parse(s) : { tour_completed: false, tooltip_dismissed: {}, help_viewed: {} }
}

function saveGuideState(state) {
  localStorage.setItem(GUIDE_KEY, JSON.stringify(state))
}

export function isTourCompleted() {
  return getGuideState().tour_completed
}

export function completeTour() {
  const s = getGuideState()
  s.tour_completed = true
  saveGuideState(s)
}

export function isTooltipDismissed(pagePath) {
  return getGuideState().tooltip_dismissed[pagePath] === true
}

export function dismissTooltip(pagePath) {
  const s = getGuideState()
  s.tooltip_dismissed[pagePath] = true
  saveGuideState(s)
}

export function isHelpViewed(pagePath) {
  return getGuideState().help_viewed[pagePath] === true
}

export function markHelpViewed(pagePath) {
  const s = getGuideState()
  s.help_viewed[pagePath] = true
  saveGuideState(s)
}

export function resetGuide() {
  localStorage.removeItem(GUIDE_KEY)
}

// Tour步骤配置 - 按角色
export const tourSteps = {
  TENANT_ADMIN: [
    { target: '.sidebar', title: '风控看板', content: '这是您的经营仪表盘，每天打开看一眼就知道库存赚了还是亏了', page: '/risk-control' },
    { target: '.dash-card:nth-child(1)', title: '健康度评分', content: '库存体检分数，满分100分。90分以上健康，70分以下要注意了' },
    { target: '.dash-card:nth-child(2)', title: '贬值金额', content: '这里显示您仓库里的货浮亏了多少钱。红色数字越大越需要关注' },
    { target: '.advice-card', title: '系统建议', content: '系统根据行情和库存状态自动给出操作建议，照做就行！' }
  ],
  PURCHASE_MGR: [
    { target: '.sidebar', title: '快速查价', content: '最常用的功能——输入规格关键字，1秒看到所有供应商价格', page: '/quick-price' },
    { target: '.sidebar', title: '智能补货', content: '需要补货时来这里。输入系数或吨位，系统自动算好每个规格补多少', page: '/replenish' },
    { target: '.sidebar', title: '安全库存', content: '每个规格该备多少货，系统自动算好了。通过调整系数来微调', page: '/safety-stock' },
    { target: '.sidebar', title: '综合比价', content: '请购单审核后一键比价，为每个规格选综合成本最低的供应商', page: '/procurement' }
  ],
  PURCHASER: [
    { target: '.sidebar', title: '快速查价', content: '输入规格关键字，1秒看到所有供应商的价格', page: '/quick-price' },
    { target: '.sidebar', title: '智能补货', content: '输入系数或吨位，系统自动算好每个规格补多少件', page: '/replenish' },
    { target: '.sidebar', title: '安全库存', content: '通过调整系数来微调安全库存，范围0.5-3.0', page: '/safety-stock' },
    { target: '.sidebar', title: '市场报价', content: '每天早上花2分钟录入行情报价，风控看板数据就更准确', page: '/market' },
    { target: '.sidebar', title: '供应商报价', content: '维护各供应商的报价信息，供比价和查价使用', page: '/supplier-price' }
  ],
  SALESMAN: [
    { target: '.sidebar', title: '快速查价', content: '客户问价格？搜索规格，1秒看到所有供应商报价', page: '/quick-price' },
    { target: '.sidebar', title: '库存总览', content: '查看当前库存情况，哪些规格有货、有多少', page: '/inventory' },
    { target: '.sidebar', title: '预警中心', content: '缺货和积压预警，帮您提前知道哪些货快没了', page: '/alerts' }
  ],
  SALES_MGR: [
    { target: '.sidebar', title: '快速查价', content: '客户问价格？搜索规格，1秒看到所有供应商报价', page: '/quick-price' },
    { target: '.sidebar', title: '库存总览', content: '查看当前库存情况', page: '/inventory' },
    { target: '.sidebar', title: '预警中心', content: '缺货和积压预警', page: '/alerts' }
  ],
  WAREHOUSE_MGR: [
    { target: '.sidebar', title: '库存总览', content: '查看所有库存明细，包括库龄、数量、状态', page: '/inventory' },
    { target: '.sidebar', title: '仓库库位', content: '管理库位信息，系统会根据出货频率推荐最优摆放位置', page: '/warehouse-manage' },
    { target: '.sidebar', title: '装车计划', content: '装车完成后确认和评分，系统会学习最优装车方案', page: '/loading-plan' }
  ],
  FINANCE: [
    { target: '.sidebar', title: '风控看板', content: '重点看健康度评分中的盈亏结构和贬值金额', page: '/risk-control' },
    { target: '.sidebar', title: '请购单', content: '查看采购请购单的金额和明细', page: '/requisition' },
    { target: '.sidebar', title: '预警中心', content: '关注积压类预警——这些都是资金占用高的库存', page: '/alerts' }
  ]
}

// 页面级Tooltip配置
export const pageTooltips = {
  '/risk-control': { target: '.el-button', content: '点击刷新可实时重新计算所有指标' },
  '/quick-price': { target: '.el-input', content: '支持模糊搜索：品类、规格、材质均可' },
  '/replenish': { target: '.el-input-number', content: '系数1.0=按安全库存补，1.5=多备50%' },
  '/safety-stock': { target: '.el-input-number', content: '调大系数=多备货，调小=少备货，范围0.5-3.0' },
  '/procurement': { target: '.el-input-number', content: '输入请购单ID后点击按钮，系统自动找最优供应商' },
  '/market': { target: '.el-tabs', content: '每天花2分钟录入报价，风控看板数据就更准确' },
  '/price-matrix': { target: '.el-select', content: '先创建模板，再配置规格行，最后预览矩阵' },
  '/loading-plan': { target: '.el-table', content: '装车完成后评分，系统会学习最优组合' },
  '/calculator': { target: '.el-button', content: '只需填4个数字，30秒算出能省多少钱' },
  '/messages': { target: '.el-tabs', content: '设置推送偏好，避免收到不需要的消息' }
}

// 帮助面板内容配置
export const helpContents = {
  '/risk-control': { title: '风控看板', desc: '每天打开看一眼就知道库存赚了还是亏了', steps: ['查看健康度评分', '关注贬值金额', '看价格趋势方向', '按系统建议操作'], faq: [{ q: '数据多久更新？', a: '每天凌晨1:30自动计算，也可手动刷新' }] },
  '/quick-price': { title: '快速查价', desc: '输入规格关键字，1秒看到所有供应商价格', steps: ['输入规格关键字', '按回车或点查询', '查看价格对比（绿色=最低价）', '参考库存列判断有无货'], faq: [{ q: '搜不到结果？', a: '请检查供应商报价是否已录入' }] },
  '/replenish': { title: '智能补货', desc: '计算每个规格需要补多少货', steps: ['选择基准和补货模式', '输入系数或目标吨位', '点击计算补货量', '查看并调整件数', '生成请购单'], faq: [{ q: '结果为空？', a: '请先执行安全库存计算' }] },
  '/safety-stock': { title: '安全库存', desc: '每个规格该备多少货', steps: ['查看系统计算的标准值', '根据行情调整系数', '确认实际安全库存'], faq: [{ q: '系数该设多少？', a: '看涨调大(1.2-1.5)，看跌调小(0.8)' }] },
  '/procurement': { title: '综合比价', desc: '六维综合成本自动比价', steps: ['输入请购单ID', '点击自动比价配货', '查看配货明细和装车方案'], faq: [{ q: '没有供应商匹配？', a: '请检查供应商报价和库存数据' }] }
}
