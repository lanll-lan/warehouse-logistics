/**
 * 本地mock数据。request.js在USE_MOCK开启时走这里，前端不用等后端就能开发。
 * 数据参考 seed.sql，结构与 docs/API契约.md 一致。
 *
 * 说明：
 * - DB 即本地假数据库，写操作（新建/拣选/确认/删除等）会同步回写 DB，
 *   保证“新增后刷新列表立刻能看到”，和真实后端行为一致。
 * - 业务规则校验（版本号、库存充足性、明细唯一性等）mock 不做，
 *   这些要等对接真实后端才验证。
 */

// 通用时间戳
const T = '2026-11-23T14:55:04'

// WLS-11：运单号自动生成（mock）。A 的后端接口就绪后，前端只换 generateTrackingNo 的调用实现。
let trackingSeq = 1

const DB = {
  user: { id: 1, username: 'admin', role: 'ADMIN', enabled: true, createdAt: T, updatedAt: T },
  products: [
    { id: 1, sku: 'P001', name: '西门子 PLC', unit: '台', enabled: true, createdAt: T, updatedAt: T },
    { id: 2, sku: 'P002', name: '工业相机', unit: '台', enabled: true, createdAt: T, updatedAt: T }
  ],
  locations: [
    { id: 1, locationCode: 'A-01', name: 'A库第一层', enabled: true, createdAt: T, updatedAt: T },
    { id: 2, locationCode: 'B-02', name: 'B库第二层', enabled: true, createdAt: T, updatedAt: T }
  ],
  inventory: [
    { id: 1, productId: 1, locationId: 1, quantity: 90, version: 1, updatedAt: T },
    { id: 2, productId: 2, locationId: 2, quantity: 50, version: 0, updatedAt: T }
  ],
  orders: [
    { id: 1, orderNo: 'ORD20261123001', customerName: '测试客户', productId: 1, quantity: 5, status: 'PENDING', createdBy: 1, createdAt: T },
    { id: 2, orderNo: 'ORD20261123002', customerName: '客户B', productId: 2, quantity: 8, status: 'SHIPPED', createdBy: 1, createdAt: T }
  ],
  outbound: [
    { id: 1, outboundNo: 'OUT20261123001', orderId: 1, inventoryId: 1, pickedQty: 5, status: 'CONFIRMED', trackingNo: 'SF1234567890', createdBy: 1, createdAt: T, confirmedBy: 1, confirmedAt: T },
    { id: 2, outboundNo: 'OUT20261123002', orderId: 2, inventoryId: 2, pickedQty: null, status: 'DRAFT', trackingNo: null, createdBy: 1, createdAt: T, confirmedBy: null, confirmedAt: null }
  ],
  // WLS-09：拣选明细（多行），按出库单 id 分组。订单需求拆到多行，逐行核对。
  outboundLines: {
    1: [{ id: 101, outboundId: 1, productId: 1, locationId: 1, requiredQty: 5, pickedQty: 5, marked: true }],
    2: [{ id: 102, outboundId: 2, productId: 2, locationId: 2, requiredQty: 8, pickedQty: null, marked: false }]
  },
  inbound: [
    { id: 1, inboundNo: 'IN20261123001', sourceName: '供应商A', status: 'DRAFT', createdBy: 1, createdAt: T, confirmedBy: null, confirmedAt: null }
  ],
  inboundLines: [
    { id: 1, inboundId: 1, productId: 1, locationId: 1, quantity: 20 }
  ],
  stockCounts: [
    { id: 1, countNo: 'SC20261123001', inventoryId: 1, systemQty: 90, actualQty: 88, stockVersion: 1, reason: '月度盘点', countedBy: 1, countedAt: T }
  ],
  movements: [
    { id: 1, inventoryId: 1, inboundLineId: null, outboundId: 1, countId: null, movementType: 'OUT', deltaQty: -5, beforeQty: 95, afterQty: 90, operatorId: 1, occurredAt: T },
    { id: 2, inventoryId: 1, inboundLineId: 1, outboundId: null, countId: null, movementType: 'IN', deltaQty: 20, beforeQty: 75, afterQty: 95, operatorId: 1, occurredAt: T }
  ],
  logistics: [
    { id: 1, externalEventId: 'EVT001', outboundId: 1, status: 'PICKED_UP', eventTime: T, receivedAt: T },
    { id: 2, externalEventId: 'EVT002', outboundId: 1, status: 'IN_TRANSIT', eventTime: T, receivedAt: T }
  ]
}

/** 取下一个自增 id */
function nextId(list) {
  return list.reduce((max, item) => Math.max(max, item.id || 0), 0) + 1
}

/** 把 url 拆成路径段，如 /inbound/1/line/2 -> ['inbound','1','line','2'] */
function segments(url) {
  return url.replace(/^\/+/, '').split('/').filter(Boolean)
}

/**
 * 按请求url和method返回假数据（即axios adapter的返回值）。
 * 新增接口时要在这里加一条匹配规则。
 */
export function mockAdapter(config) {
  const url = config.url || ''
  const method = (config.method || 'get').toLowerCase()
  const body = config.data ? JSON.parse(config.data) : {}
  const params = config.params || {}
  const seg = segments(url)
  let data = null

  // ---------- 登录与用户 ----------
  if (url === '/login') {
    data = { token: 'mock-token', user: DB.user }
  } else if (url === '/user/info') {
    data = DB.user

  // ---------- 商品 / 库位（WLS-04） ----------
  } else if (url.indexOf('/products') === 0) {
    data = DB.products.filter(p => !params.enabled || p.enabled === (params.enabled === 'true' || params.enabled === true))
  } else if (url.indexOf('/locations') === 0) {
    data = DB.locations.filter(l => !params.enabled || l.enabled === (params.enabled === 'true' || params.enabled === true))

  // ---------- 库存 ----------
  } else if (url.indexOf('/inventory') === 0) {
    data = DB.inventory

  // ---------- 订单 ----------
  } else if (url.indexOf('/orders') === 0 && method === 'post') {
    const order = {
      id: nextId(DB.orders),
      status: 'PENDING',
      createdAt: T,
      orderNo: body.orderNo,
      customerName: body.customerName,
      productId: Number(body.productId),
      quantity: Number(body.quantity),
      createdBy: Number(body.createdBy)
    }
    DB.orders.push(order)
    data = order
  } else if (url.indexOf('/orders') === 0) {
    data = DB.orders
  // ---------- 出库 ----------
  // WLS-09：拣选明细（多行），可反复保存
  } else if (seg[0] === 'outbound' && seg[2] === 'lines' && method === 'post') {
    const id = seg[1]
    const lines = (body.lines || []).map((line, index) =>
      Object.assign({}, line, {
        id: line.id || Date.now() + index,
        outboundId: Number(id)
      })
    )
    DB.outboundLines[id] = lines
    const out = DB.outbound.find(o => String(o.id) === String(id))
    if (out) {
      const marked = lines.filter(l => l.marked)
      out.pickedQty = marked.length ? marked.reduce((sum, l) => sum + Number(l.pickedQty || 0), 0) : null
    }
    data = lines
  } else if (seg[0] === 'outbound' && seg[2] === 'lines') {
    data = DB.outboundLines[seg[1]] || []
  } else if (seg[0] === 'outbound' && seg[2] === 'tracking-no') {
    // WLS-11：mock 生成运单号；对接真实接口后删掉这条规则即可
    data = 'SF' + Date.now().toString().slice(-10) + String(trackingSeq++).padStart(3, '0')
  } else if (url === '/outbound/draft') {
    const outbound = {
      id: nextId(DB.outbound),
      status: 'DRAFT',
      pickedQty: null,
      trackingNo: null,
      confirmedBy: null,
      confirmedAt: null,
      createdAt: T,
      outboundNo: body.outboundNo,
      orderId: Number(body.orderId),
      inventoryId: Number(body.inventoryId),
      createdBy: Number(body.createdBy)
    }
    DB.outbound.push(outbound)
    const order = DB.orders.find(o => o.id === outbound.orderId)
    const inv = DB.inventory.find(i => i.id === outbound.inventoryId)
    DB.outboundLines[String(outbound.id)] = [{
      id: Date.now(),
      outboundId: outbound.id,
      productId: order ? order.productId : null,
      locationId: inv ? inv.locationId : null,
      requiredQty: order ? order.quantity : 0,
      pickedQty: null,
      marked: false
    }]
    data = outbound
  } else if (seg[0] === 'outbound' && seg[2]) {
    // /outbound/{id}/pick | /confirm | /withdraw
    const outbound = DB.outbound.find(o => String(o.id) === String(seg[1]))
    if (seg[2] === 'pick') {
      if (outbound) {
        outbound.pickedQty = Number(body.pickedQty)
        outbound.status = 'PICKED'
      }
      data = null
    } else if (seg[2] === 'confirm') {
      if (outbound) {
        outbound.status = 'CONFIRMED'
        outbound.trackingNo = body.trackingNo || outbound.trackingNo
        outbound.confirmedBy = Number(body.confirmedBy) || 1
        outbound.confirmedAt = T
        const order = DB.orders.find(o => o.id === outbound.orderId)
        if (order) order.status = 'SHIPPED'
      }
      data = null
    } else if (seg[2] === 'withdraw') {
      if (outbound && outbound.status === 'PICKED') {
        outbound.status = 'DRAFT'
        outbound.pickedQty = null
      }
      data = null
    }

  } else if (url.indexOf('/outbound') === 0) {
    data = DB.outbound.filter(o =>
      (!params.outboundNo || o.outboundNo.indexOf(params.outboundNo) >= 0) &&
      (!params.status || o.status === params.status))

  // ---------- 入库（WLS-05） ----------
  } else if (/^\/inbound\/\d+\/line\/\d+$/.test(url)) {
    // DELETE /inbound/{id}/line/{lineId}
    const lineId = Number(seg[3])
    DB.inboundLines = DB.inboundLines.filter(l => l.id !== lineId)
    data = null
  } else if (/^\/inbound\/\d+\/line/.test(url)) {
    const inboundId = Number(seg[1])
    if (method === 'get') {
      data = DB.inboundLines.filter(l => l.inboundId === inboundId)
    } else {
      const line = {
        id: nextId(DB.inboundLines),
        inboundId,
        productId: Number(body.productId),
        locationId: Number(body.locationId),
        quantity: Number(body.quantity)
      }
      DB.inboundLines.push(line)
      data = line
    }
  } else if (/^\/inbound\/\d+\/confirm$/.test(url)) {
    const inbound = DB.inbound.find(i => i.id === Number(seg[1]))
    if (inbound) {
      inbound.status = 'CONFIRMED'
      inbound.confirmedBy = Number(body.confirmedBy || DB.user.id)
      inbound.confirmedAt = T
    }
    data = null
  } else if (url === '/inbound/draft') {
    const inbound = {
      id: nextId(DB.inbound),
      status: 'DRAFT',
      confirmedBy: null,
      confirmedAt: null,
      createdAt: T,
      inboundNo: body.inboundNo,
      sourceName: body.sourceName,
      createdBy: Number(body.createdBy)
    }
    DB.inbound.push(inbound)
    data = inbound
  } else if (url.indexOf('/inbound') === 0) {
    data = DB.inbound

  // ---------- 盘点（WLS-06） ----------
  } else if (/^\/stock-count\/\d+\/submit$/.test(url)) {
    data = null
  } else if (url.indexOf('/stock-count') === 0 && method === 'post') {
    const inventory = DB.inventory.find(i => i.id === Number(body.inventoryId))
    const count = {
      id: nextId(DB.stockCounts),
      systemQty: inventory ? inventory.quantity : 0,
      stockVersion: inventory ? inventory.version : 0,
      countedAt: T,
      countNo: body.countNo,
      inventoryId: Number(body.inventoryId),
      actualQty: Number(body.actualQty),
      reason: body.reason,
      countedBy: Number(body.countedBy)
    }
    DB.stockCounts.push(count)
    data = count
  } else if (url.indexOf('/stock-count') === 0) {
    data = DB.stockCounts

  // ---------- 库存流水（WLS-07） ----------
  } else if (url.indexOf('/movements') === 0) {
    data = DB.movements.filter(m =>
      (!params.inventoryId || m.inventoryId === Number(params.inventoryId)) &&
      (!params.movementType || m.movementType === params.movementType)
    )

  // ---------- 物流轨迹（WLS-07） ----------
  } else if (url.indexOf('/logistics/pending') === 0) {
    // 已确认且尚无轨迹的出库单，按确认时间倒序（与后端一致）
    data = DB.outbound.filter(o => o.status === 'CONFIRMED' &&
      !DB.logistics.some(e => e.outboundId === o.id))
  } else if (url.indexOf('/logistics/push') === 0) {
    const statusOrder = ['PICKED_UP', 'IN_TRANSIT', 'DELIVERED']
    const eventId = body.externalEventId
    const outboundId = Number(body.outboundId)
    const status = body.status
    const eventTime = body.eventTime
    const existed = DB.logistics.find(e => e.externalEventId === eventId)
    if (existed) {
      // 幂等：内容与原来一致则原样返回
      if (existed.outboundId === outboundId && existed.status === status && existed.eventTime === eventTime) {
        data = existed
        return Promise.resolve({ data: { code: 200, message: 'success', data }, status: 200, statusText: 'OK', headers: {}, config, request: {} })
      }
      throw new Error('事件号重复但内容不一致')
    }
    const history = DB.logistics.filter(e => e.outboundId === outboundId)
      .sort((a, b) => b.eventTime.localeCompare(a.eventTime))
    if (history.length === 0) {
      if (status !== 'PICKED_UP') throw new Error('首条事件必须是已揽收')
    } else {
      const last = history[0]
      if (last.status === status) throw new Error('该运单已存在相同状态的事件')
      if (statusOrder.indexOf(status) !== statusOrder.indexOf(last.status) + 1) throw new Error('状态推进不合法')
      if (eventTime < last.eventTime) throw new Error('事件时间早于上一条事件')
    }
    const event = { id: nextId(DB.logistics), receivedAt: T, ...body, outboundId }
    DB.logistics.push(event)
    data = event
  } else if (url.indexOf('/logistics/') === 0) {
    data = DB.logistics.filter(e => e.outboundId === Number(seg[1]))
      .sort((a, b) => b.eventTime.localeCompare(a.eventTime))
  } else {
    data = null
  }

  return Promise.resolve({
    data: { code: 200, message: 'success', data },
    status: 200,
    statusText: 'OK',
    headers: {},
    config,
    request: {}
  })
}
