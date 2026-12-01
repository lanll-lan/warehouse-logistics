/**
 * 前端本地数据字典（纯前端枚举：单据状态、流水类型等）。
 *
 * 说明：商品（product）与库位（location）属于后端基础资料，
 * 自 WLS-08 起由接口下发，列表与回显统一走 Vuex（见 store/index.js），
 * 不再在此维护静态映射。
 */

export const ORDER_STATUS = {
  PENDING: { label: '待发货', type: 'warning' },
  SHIPPED: { label: '已发货', type: 'success' }
}

export const OUTBOUND_STATUS = {
  DRAFT: { label: '草稿', type: 'info' },
  PICKED: { label: '已拣选', type: 'warning' },
  CONFIRMED: { label: '已确认', type: 'success' }
}

export const ORDER_STATUS_OPTIONS = [
  { value: 'PENDING', label: '待发货' },
  { value: 'SHIPPED', label: '已发货' }
]

export const OUTBOUND_STATUS_OPTIONS = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PICKED', label: '已拣选' },
  { value: 'CONFIRMED', label: '已确认' }
]

export function orderStatus(value) {
  return ORDER_STATUS[value] || { label: value || '-', type: 'info' }
}

export function outboundStatus(value) {
  return OUTBOUND_STATUS[value] || { label: value || '-', type: 'info' }
}
