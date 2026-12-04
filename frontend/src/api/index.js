import request from './request'

/**
 * 所有接口集中在此，路径严格对应 docs/API契约.md。
 * 新接口的SQL/Controller由各任务负责人补，前端先用mock开关独立开发。
 */

// 登录与用户
export const authApi = {
  login: data => request.post('/login', data),
  info: () => request.get('/user/info')
}

// 库存（已完成）
export const inventoryApi = {
  list: params => request.get('/inventory', { params })
}

// 订单（已完成）
export const orderApi = {
  list: params => request.get('/orders', { params }),
  create: data => request.post('/orders', data)
}

// 出库（基础已完成，withdraw由WLS-03补后端）
export const outboundApi = {
  list: params => request.get('/outbound', { params }),
  draft: data => request.post('/outbound/draft', data),
  pick: (id, pickedQty) =>
    request.put('/outbound/' + id + '/pick', { pickedQty: String(pickedQty) }),
  confirm: (id, trackingNo, confirmedBy) =>
    request.post('/outbound/' + id + '/confirm', {
      trackingNo: String(trackingNo),
      confirmedBy: String(confirmedBy)
    }),
  withdraw: id => request.post('/outbound/' + id + '/withdraw'),

  // WLS-09：拣选明细多行草稿，可反复保存
  lines: id => request.get('/outbound/' + id + '/lines'),
  saveLines: (id, lines) => request.post('/outbound/' + id + '/lines', { lines }),

  // WLS-11：运单号自动生成。当前走 mock；A 的接口就绪后把这里的 URL/请求体换成真实契约即可，
  // 页面组件（Outbound.vue 的 generateTracking）不用改。
  generateTrackingNo: id => request.post('/outbound/' + id + '/tracking-no')
}

// 商品与库位（WLS-04）
export const productApi = {
  list: params => request.get('/products', { params })
}

export const locationApi = {
  list: params => request.get('/locations', { params })
}

// 入库（WLS-05）
export const inboundApi = {
  list: params => request.get('/inbound', { params }),
  createDraft: data => request.post('/inbound/draft', data),
  getLines: id => request.get('/inbound/' + id + '/line'),
  addLine: (id, data) => request.post('/inbound/' + id + '/line', data),
  removeLine: (id, lineId) => request.delete('/inbound/' + id + '/line/' + lineId),
  confirm: id => request.post('/inbound/' + id + '/confirm')
}

// 盘点（WLS-06）
export const stockCountApi = {
  list: params => request.get('/stock-count', { params }),
  create: data => request.post('/stock-count', data),
  submit: id => request.post('/stock-count/' + id + '/submit')
}

// 库存流水（WLS-07）
export const movementApi = {
  list: params => request.get('/movements', { params })
}

// 物流轨迹（WLS-07）
export const logisticsApi = {
  list: outboundId => request.get('/logistics/' + outboundId),
  pending: () => request.get('/logistics/pending'),
  push: data => request.post('/logistics/push', data)
}
