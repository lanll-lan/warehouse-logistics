<template>
  <div>
    <h2 class="page-header">出库管理</h2>

    <el-form :inline="true" :model="query" class="query-form">
      <el-form-item label="出库单号">
        <el-input
          v-model="query.outboundNo"
          clearable
          placeholder="模糊查询"
          style="width: 180px"
          @keyup.enter.native="loadData"
        ></el-input>
      </el-form-item>
      <el-form-item label="状态">
        <el-select
          v-model="query.status"
          clearable
          placeholder="全部状态"
          style="width: 140px"
        >
          <el-option
            v-for="s in statusOptions"
            :key="s.value"
            :label="s.label"
            :value="s.value"
          ></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" @click="loadData">查询</el-button>
        <el-button icon="el-icon-refresh" @click="resetQuery">重置</el-button>
        <el-button type="success" icon="el-icon-plus" @click="openCreate">新建出库单</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="list" border v-loading="loading" style="width: 100%">
      <el-table-column prop="id" label="ID" width="70"></el-table-column>
      <el-table-column prop="outboundNo" label="出库单号" min-width="160"></el-table-column>
      <el-table-column label="关联订单" min-width="150">
        <template slot-scope="scope">订单 #{{ scope.row.orderId }}</template>
      </el-table-column>
      <el-table-column label="关联库存" min-width="120">
        <template slot-scope="scope">库存 #{{ scope.row.inventoryId }}</template>
      </el-table-column>
      <el-table-column label="实拣量" width="95">
        <template slot-scope="scope">
          {{ scope.row.pickedQty == null ? '-' : scope.row.pickedQty }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="105">
        <template slot-scope="scope">
          <el-tag :type="outboundStatus(scope.row.status).type" size="small">
            {{ outboundStatus(scope.row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="运单号" min-width="150">
        <template slot-scope="scope">{{ scope.row.trackingNo || '-' }}</template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" min-width="175"></el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template slot-scope="scope">
          <el-button
            v-if="scope.row.status === 'DRAFT'"
            type="primary"
            size="mini"
            @click="openPick(scope.row)"
          >拣选/编辑</el-button>
          <el-button
            v-if="scope.row.status === 'PICKED'"
            type="success"
            size="mini"
            @click="openConfirm(scope.row)"
          >确认出库</el-button>
          <span v-if="scope.row.status === 'CONFIRMED'" class="done-text">已完成</span>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新建出库单（草稿） -->
    <el-dialog
      title="新建出库单（草稿）"
      :visible.sync="createVisible"
      width="620px"
      @closed="resetCreateForm"
    >
      <el-form
        :model="createForm"
        :rules="createRules"
        ref="createForm"
        label-width="100px"
        v-loading="optionsLoading"
      >
        <el-form-item label="出库单号" prop="outboundNo">
          <el-input v-model="createForm.outboundNo" placeholder="如 OUT20261117002"></el-input>
        </el-form-item>
        <el-form-item label="关联订单" prop="orderId">
          <el-select
            v-model="createForm.orderId"
            placeholder="请选择待发货订单"
            style="width: 100%"
            filterable
          >
            <el-option
              v-for="o in orderOptions"
              :key="o.id"
              :label="orderOptionLabel(o)"
              :value="o.id"
            ></el-option>
          </el-select>
          <div v-if="!optionsLoading && orderOptions.length === 0" class="form-tip">
            暂无可出库订单（仅"待发货且未关联出库单"的订单可选）
          </div>
        </el-form-item>
        <el-form-item label="出库库存" prop="inventoryId">
          <el-select
            v-model="createForm.inventoryId"
            placeholder="请选择库存记录"
            style="width: 100%"
            filterable
          >
            <el-option
              v-for="inv in inventoryOptions"
              :key="inv.id"
              :label="inventoryOptionLabel(inv)"
              :value="inv.id"
            ></el-option>
          </el-select>
        </el-form-item>
      </el-form>
      <div slot="footer">
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">确 定</el-button>
      </div>
    </el-dialog>

    <!-- 拣选（WLS-09：多行拣选明细 + 草稿可反复保存 + 数量核对后标记） -->
    <el-dialog
      title="出库作业 · 拣选"
      :visible.sync="pickVisible"
      width="980px"
      @closed="resetPickForm"
    >
      <div class="pick-summary">
        <span>出库单号：<b>{{ pickForm.outboundNo }}</b></span>
        <span>关联订单：<b>{{ pickForm.orderNo || ('#' + pickForm.orderId) }}</b></span>
        <span>订单需求：<b>{{ pickForm.demandQty }}</b></span>
        <span :class="demandMatch ? 'demand-ok' : 'demand-warn'">
          明细需求合计：{{ totalRequired }} / {{ pickForm.demandQty }}
        </span>
      </div>

      <el-table :data="pickForm.lines" border size="mini" style="width: 100%">
        <el-table-column type="index" label="#" width="45" align="center"></el-table-column>
        <el-table-column label="货品" min-width="170">
          <template slot-scope="scope">
            <el-select
              v-model="scope.row.productId"
              size="mini"
              placeholder="货品"
              :disabled="scope.row.marked"
              style="width: 100%"
            >
              <el-option
                v-for="p in productOptions"
                :key="p.value"
                :label="p.label"
                :value="p.value"
              ></el-option>
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="库位" min-width="150">
          <template slot-scope="scope">
            <el-select
              v-model="scope.row.locationId"
              size="mini"
              placeholder="库位"
              :disabled="scope.row.marked"
              style="width: 100%"
            >
              <el-option
                v-for="l in locationOptions"
                :key="l.value"
                :label="l.label"
                :value="l.value"
              ></el-option>
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="需求数量" width="130" align="center">
          <template slot-scope="scope">
            <el-input-number
              v-model="scope.row.requiredQty"
              :min="0"
              :step="1"
              size="mini"
              controls-position="right"
              :disabled="scope.row.marked"
              style="width: 110px"
            ></el-input-number>
          </template>
        </el-table-column>
        <el-table-column label="实拣数量" width="130" align="center">
          <template slot-scope="scope">
            <el-input-number
              v-model="scope.row.pickedQty"
              :min="0"
              :step="1"
              size="mini"
              controls-position="right"
              :disabled="scope.row.marked"
              style="width: 110px"
            ></el-input-number>
          </template>
        </el-table-column>
        <el-table-column label="标记状态" width="100" align="center">
          <template slot-scope="scope">
            <el-tag :type="scope.row.marked ? 'success' : 'info'" size="mini">
              {{ scope.row.marked ? '已标记' : '未标记' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template slot-scope="scope">
            <el-button
              v-if="!scope.row.marked"
              type="primary"
              size="mini"
              @click="markLine(scope.row)"
            >标记已拣选</el-button>
            <el-button v-else size="mini" @click="unmarkLine(scope.row)">取消标记</el-button>
            <el-button
              type="danger"
              icon="el-icon-delete"
              size="mini"
              :disabled="scope.row.marked"
              @click="removeLine(scope.$index)"
            ></el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pick-toolbar">
        <el-button size="mini" icon="el-icon-plus" @click="addLine">添加明细</el-button>
        <span class="pick-hint">
          规则：实拣数量 ≠ 需求数量时弹提示且不能标记；已标记行的数量会被锁定。
        </span>
      </div>

      <div slot="footer">
        <el-button @click="pickVisible = false">取消</el-button>
        <el-button :loading="savingDraft" @click="saveDraft">保存草稿</el-button>
        <el-button
          type="primary"
          :loading="picking"
          :disabled="!allMarked"
          @click="submitPick"
        >完成拣选</el-button>
      </div>
    </el-dialog>

    <!-- 确认出库（WLS-11：提交明细预览 + 运单号自动生成 + 提交后锁定） -->
    <el-dialog
      title="确认出库"
      :visible.sync="confirmVisible"
      width="560px"
      @closed="resetConfirmForm"
    >
      <el-form
        :model="confirmForm"
        :rules="confirmRules"
        ref="confirmForm"
        label-width="100px"
      >
        <el-form-item label="出库单号">
          <span>{{ confirmForm.outboundNo }}</span>
        </el-form-item>
        <el-form-item label="实拣数量">
          <span>{{ confirmForm.pickedQty }}</span>
        </el-form-item>
        <el-form-item label="运单号" prop="trackingNo">
          <div class="tracking-row">
            <el-input
              v-model="confirmForm.trackingNo"
              readonly
              placeholder="点击右侧按钮生成运单号"
            ></el-input>
            <el-button :loading="generating" @click="generateTracking">生成运单号</el-button>
          </div>
          <div class="form-tip">
            运单号由系统自动生成（当前为 mock 数据，待 A 的接口就绪后替换 generateTrackingNo 的实现）。
          </div>
        </el-form-item>
      </el-form>
            <el-divider content-position="left">出库复核</el-divider>
      <p v-if="!review">正在读取复核数据…</p>
      <el-alert v-else-if="review.error" :title="review.error" type="error" :closable="false" />
      <template v-else>
        <p>库存校验：{{ review.stockError || '通过' }}</p>
        <p>资料校验：{{ review.orderError || '通过' }}</p>
        <el-table v-if="review.lines.length" :data="review.lines" size="mini" border>
          <el-table-column label="货品">
            <template slot-scope="scope">{{ productLabel(scope.row.productId) }}</template>
          </el-table-column>
          <el-table-column label="库位">
            <template slot-scope="scope">{{ locationLabel(scope.row.locationId) }}</template>
          </el-table-column>
          <el-table-column prop="requiredQty" label="需求数量" />
          <el-table-column prop="pickedQty" label="实拣数量" />
        </el-table>
      </template>
      <el-divider content-position="left">本次提交会改什么</el-divider>
      <div class="commit-preview">
        <div class="commit-item">
          <span class="commit-label">库存</span>
          <span>库存 #{{ confirmForm.inventoryId }} 扣减 {{ confirmForm.pickedQty }}</span>
        </div>
        <div class="commit-item">
          <span class="commit-label">流水</span>
          <span>新增 1 条 OUT 流水，变动 -{{ confirmForm.pickedQty }}</span>
        </div>
        <div class="commit-item">
          <span class="commit-label">状态</span>
          <span>
            出库单 → 已确认；订单 {{ confirmForm.orderNo || ('#' + confirmForm.orderId) }} → 已发货
          </span>
        </div>
        <div class="commit-item">
          <span class="commit-label">运单号</span>
          <span>{{ confirmForm.trackingNo || '自动生成' }}（系统生成，无需手填）</span>
        </div>
      </div>

      <div slot="footer">
        <el-button @click="confirmVisible = false">关 闭</el-button>
                <el-button
          v-if="!confirmDone"
          :loading="withdrawing"
          :disabled="confirming"
          @click="withdrawReview"
        >撤回复核</el-button>
        <el-button
          v-if="!confirmDone"
          type="primary"
          :loading="confirming"
          :disabled="withdrawing || !review || !review.passed"
          @click="submitConfirm"
        >确认出库</el-button>
        <el-tag v-else type="success">已提交，不可再次操作</el-tag>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import { outboundApi, orderApi, inventoryApi } from '../api'
import { currentUserId } from '../utils/auth'
import {
  OUTBOUND_STATUS_OPTIONS,
  outboundStatus
} from '../data/dictionary'

export default {
  name: 'Outbound',
  data() {
    return {
      loading: false,
      list: [],
      query: { outboundNo: '', status: '' },
      statusOptions: OUTBOUND_STATUS_OPTIONS,

      // 新建草稿
      createVisible: false,
      optionsLoading: false,
      orderOptions: [],
      inventoryOptions: [],
      createForm: this.emptyCreateForm(),
      createRules: {
        outboundNo: [{ required: true, message: '请输入出库单号', trigger: 'blur' }],
        orderId: [{ required: true, message: '请选择关联订单', trigger: 'change' }],
        inventoryId: [{ required: true, message: '请选择出库库存', trigger: 'change' }]
      },
      creating: false,

      // 拣选（WLS-09：多行明细）
      pickVisible: false,
      pickForm: this.emptyPickForm(),
      savingDraft: false,
      picking: false,

      // 确认出库（WLS-11：运单号自动生成）
      confirmVisible: false,
      confirmForm: { id: null, outboundNo: '', pickedQty: null, trackingNo: '' },
      confirmRules: {
        trackingNo: [{ required: true, message: '请生成运单号', trigger: 'change' }]
      },
      confirming: false,
      withdrawing: false,
      review: null,
      generating: false,
      confirmDone: false
    }
  },
  computed: {
    // 货品/库位下拉（WLS-08 起由后端接口下发，经 Vuex 缓存）
    productOptions() {
      return (this.$store.state.products || []).map(p => ({
        value: p.id,
        label: p.sku + ' ' + p.name
      }))
    },
    locationOptions() {
      return (this.$store.state.locations || []).map(l => ({
        value: l.id,
        label: l.locationCode + ' ' + l.name
      }))
    },
    totalRequired() {
      return this.pickForm.lines.reduce((sum, l) => sum + Number(l.requiredQty || 0), 0)
    },
    demandMatch() {
      return this.totalRequired === Number(this.pickForm.demandQty || 0)
    },
    allMarked() {
      return this.pickForm.lines.length > 0 && this.pickForm.lines.every(l => l.marked)
    }
  },
  methods: {
    outboundStatus,
    productLabel(id) {
      return this.$store.getters.productLabel(id)
    },
    locationLabel(id) {
      return this.$store.getters.locationLabel(id)
    },
    emptyCreateForm() {
      return { outboundNo: '', orderId: null, inventoryId: null }
    },
    emptyPickForm() {
      return {
        id: null,
        outboundNo: '',
        orderId: null,
        orderNo: '',
        demandQty: 0,
        inventoryId: null,
        lines: []
      }
    },
    orderOptionLabel(o) {
      return (
        o.orderNo +
        ' | ' + o.customerName +
        ' | ' + this.productLabel(o.productId) +
        ' | 需求' + o.quantity
      )
    },
    inventoryOptionLabel(inv) {
      return (
        '库存#' + inv.id +
        ' | ' + this.productLabel(inv.productId) +
        ' | ' + this.locationLabel(inv.locationId) +
        ' | 可用' + inv.quantity
      )
    },
    loadData() {
      this.loading = true
      const params = {}
      if (this.query.outboundNo) params.outboundNo = this.query.outboundNo
      if (this.query.status) params.status = this.query.status
      outboundApi
        .list(params)
        .then(data => {
          this.list = data || []
        })
        .catch(() => {})
        .finally(() => {
          this.loading = false
        })
    },
    resetQuery() {
      this.query = { outboundNo: '', status: '' }
      this.loadData()
    },

    // ---------- 新建草稿 ----------
    openCreate() {
      this.createVisible = true
      this.optionsLoading = true
      // 后端无 product/location/订单下拉接口，这里临时取列表并在前端组装选项；
      // 过滤掉已有出库单的订单（数据库 order_id 有唯一约束）。
      Promise.all([orderApi.list(), inventoryApi.list(), outboundApi.list()])
        .then(([orders, inventories, outbounds]) => {
          const usedOrderIds = new Set((outbounds || []).map(o => o.orderId))
          this.orderOptions = (orders || []).filter(
            o => o.status === 'PENDING' && !usedOrderIds.has(o.id)
          )
          this.inventoryOptions = inventories || []
        })
        .catch(() => {})
        .finally(() => {
          this.optionsLoading = false
        })
    },
    resetCreateForm() {
      this.createForm = this.emptyCreateForm()
      if (this.$refs.createForm) this.$refs.createForm.resetFields()
    },
    submitCreate() {
      this.$refs.createForm.validate(valid => {
        if (!valid) return
        const createdBy = currentUserId()
        if (!createdBy) {
          this.$message.error('登录态异常，请重新登录')
          return
        }
        this.creating = true
        outboundApi
          .draft({
            outboundNo: this.createForm.outboundNo,
            orderId: String(this.createForm.orderId),
            inventoryId: String(this.createForm.inventoryId),
            createdBy: String(createdBy)
          })
          .then(() => {
            this.$message.success('出库草稿创建成功')
            this.createVisible = false
            this.loadData()
          })
          .catch(() => {})
          .finally(() => {
            this.creating = false
          })
      })
    },

    // ---------- 拣选（WLS-09） ----------
    openPick(row) {
      const form = this.emptyPickForm()
      form.id = row.id
      form.outboundNo = row.outboundNo
      form.orderId = row.orderId
      form.inventoryId = row.inventoryId
      this.pickForm = form
      this.pickVisible = true
      // 订单需求 + 已保存的多行拣选明细
      Promise.all([outboundApi.lines(row.id), orderApi.list(), inventoryApi.list()])
        .then(([lines, orders, inventories]) => {
          const order = (orders || []).find(o => o.id === row.orderId)
          const inv = (inventories || []).find(i => i.id === row.inventoryId)
          form.orderNo = order ? order.orderNo : ''
          form.demandQty = order ? order.quantity : 0
          if (lines && lines.length) {
            form.lines = lines.map(l => Object.assign({}, l))
          } else {
            form.lines = [{
              id: null,
              outboundId: row.id,
              productId: order ? order.productId : null,
              locationId: inv ? inv.locationId : null,
              requiredQty: order ? order.quantity : 0,
              pickedQty: row.pickedQty == null ? null : row.pickedQty,
              marked: false
            }]
          }
        })
        .catch(() => {})
    },
    resetPickForm() {
      this.pickForm = this.emptyPickForm()
    },
    addLine() {
      const first = this.pickForm.lines[0]
      this.pickForm.lines.push({
        id: null,
        outboundId: this.pickForm.id,
        productId: first ? first.productId : null,
        locationId: first ? first.locationId : null,
        requiredQty: 0,
        pickedQty: null,
        marked: false
      })
    },
    removeLine(index) {
      this.pickForm.lines.splice(index, 1)
    },
    markLine(row) {
      if (row.pickedQty == null || row.pickedQty === '') {
        this.$message.warning('请先录入实拣数量')
        return
      }
      if (Number(row.requiredQty) <= 0 || Number(row.pickedQty) <= 0) {
        this.$message.warning('需求数量与实拣数量需大于 0')
        return
      }
      if (Number(row.pickedQty) !== Number(row.requiredQty)) {
        this.$message.warning(
          '实拣数量 ' + row.pickedQty + ' 与需求数量 ' + row.requiredQty +
          ' 不一致，请核对后再标记'
        )
        return
      }
      row.marked = true
      this.$message.success('已标记，实拣数量已锁定')
    },
    unmarkLine(row) {
      row.marked = false
    },
    saveDraft() {
      this.savingDraft = true
      outboundApi
        .saveLines(this.pickForm.id, this.pickForm.lines)
        .then(lines => {
          if (lines && lines.length) this.pickForm.lines = lines
          this.$message.success('草稿已保存，可继续修改并反复保存')
          this.loadData()
        })
        .catch(() => {})
        .finally(() => {
          this.savingDraft = false
        })
    },
    submitPick() {
      if (!this.allMarked) {
        this.$message.warning('请先完成所有明细的标记，且实拣数量需与需求数量一致')
        return
      }
      const { id, lines } = this.pickForm
      const totalPicked = lines.reduce(
        (sum, line) => sum + Number(line.pickedQty || 0), 0
      )
      this.picking = true
      outboundApi
        .saveLines(id, lines)
        .then(() => outboundApi.pick(id, totalPicked))
        .then(() => {
          this.$message.success('拣选完成，单据状态已更新为「已拣选」')
          this.pickVisible = false
          this.loadData()
        })
        .catch(() => {})
        .finally(() => {
          this.picking = false
        })
    },

    // ---------- 确认出库（WLS-11） ----------
        openConfirm(row) {
      if (row.status !== 'PICKED') return
      this.confirmDone = false
      this.confirmForm = {
        id: row.id,
        outboundNo: row.outboundNo,
        pickedQty: row.pickedQty,
        inventoryId: row.inventoryId,
        orderId: row.orderId,
        orderNo: '',
        trackingNo: ''
      }
      this.confirmVisible = true
      this.loadReview()
      this.generateTracking()
    },
    async loadReview() {
      const form = this.confirmForm
      this.review = null

      try {
        const [lines, orders, inventories] = await Promise.all([
          outboundApi.lines(form.id),
          orderApi.list(),
          inventoryApi.list()
        ])
        if (form !== this.confirmForm || !this.confirmVisible) return

        const order = (orders || []).find(item =>
          String(item.id) === String(form.orderId)
        )
        form.orderNo = order ? order.orderNo : ''
        this.review = this.checkReview(
          lines || [], order, inventories || [], form.pickedQty
        )
      } catch {
        if (form === this.confirmForm && this.confirmVisible) {
          this.review = { error: '复核数据读取失败，请关闭弹窗后重试', passed: false }
        }
      }
    },
    checkReview(lines, order, inventories, pickedQty) {
      const total = lines.reduce((sum, line) => sum + Number(line.pickedQty), 0)
      const orderMatches = Boolean(order) && lines.length > 0 &&
        total === Number(order.quantity) && total === Number(pickedQty) &&
        lines.every(line => {
          const qty = Number(line.pickedQty)
          return line.marked && Number.isInteger(qty) && qty > 0 &&
            qty === Number(line.requiredQty) &&
            String(line.productId) === String(order.productId) &&
            line.locationId != null
        })

      const neededByLocation = new Map()
      for (const line of lines) {
        const key = `${line.productId}:${line.locationId}`
        const group = neededByLocation.get(key) || {
          productId: line.productId,
          locationId: line.locationId,
          needed: 0
        }
        group.needed += Number(line.pickedQty)
        neededByLocation.set(key, group)
      }

      let stockError = lines.length ? '' : '暂无可复核的拣选明细'
      for (const group of neededByLocation.values()) {
        const stock = inventories.find(item =>
          String(item.productId) === String(group.productId) &&
          String(item.locationId) === String(group.locationId)
        )
        const available = stock ? Number(stock.quantity) : 0
        if (!Number.isFinite(available) || !Number.isFinite(group.needed) || group.needed <= 0) {
          stockError = '库存或实拣数量无效'
          break
        }
        if (available < group.needed) {
          stockError = `库存不足：${this.locationLabel(group.locationId)} 可用 ${available}，需出库 ${group.needed}`
          break
        }
      }

      return {
        lines,
        stockError,
        orderError: orderMatches ? '' : '订单货品、需求数量或拣选明细不一致',
        passed: orderMatches && !stockError
      }
    },
    // 运单号自动生成：当前走 mock。A 的接口就绪后只需改 api/index.js 中的 generateTrackingNo，
    // 这里的界面与调用方式保持不变。
    generateTracking() {
      if (!this.confirmForm.id) return
      this.generating = true
      outboundApi
        .generateTrackingNo(this.confirmForm.id)
        .then(no => {
          this.confirmForm.trackingNo = no
          this.$message.success('运单号已自动生成')
        })
        .catch(() => {})
        .finally(() => {
          this.generating = false
        })
    },
    resetConfirmForm() {
      this.confirmForm = {
        id: null, outboundNo: '', pickedQty: null,
        inventoryId: null, orderId: null, orderNo: '', trackingNo: ''
      }
      this.confirmDone = false
      if (this.$refs.confirmForm) this.$refs.confirmForm.resetFields()
    },
        async withdrawReview() {
      const { id } = this.confirmForm
      if (!id || this.withdrawing || this.confirming || this.confirmDone) return

      this.withdrawing = true
      try {
        await outboundApi.withdraw(id)
        if (this.confirmForm.id === id) this.confirmVisible = false
        this.$message.success('已撤回复核，出库单已退回草稿')
        this.loadData()
      } catch {
        this.$message.error('撤回复核失败，请重试')
      } finally {
        this.withdrawing = false
      }
    },
    submitConfirm() {
      if (this.confirmDone || this.confirming || this.withdrawing || !this.review || !this.review.passed) return
      this.$refs.confirmForm.validate(valid => {
        if (!valid) return
        const confirmedBy = currentUserId()
        if (!confirmedBy) {
          this.$message.error('登录态异常，请重新登录')
          return
        }
        this.confirming = true
        outboundApi
          .confirm(this.confirmForm.id, this.confirmForm.trackingNo, confirmedBy)
          .then(() => {
            this.confirmDone = true
            this.$message.success('确认出库成功，库存已扣减')
            // 不关闭弹窗：按钮已隐藏，避免重复提交；关闭后才重置状态
            this.loadData()
          })
          .catch(() => {})
          .finally(() => {
            this.confirming = false
          })
      })
    }
  },
  created() {
    this.$store.dispatch('fetchProducts')
    this.$store.dispatch('fetchLocations')
    this.loadData()
  }
}
</script>

<style scoped>
.page-header {
  margin-bottom: 15px;
  font-size: 20px;
}
.query-form {
  background: #fafafa;
  padding: 12px 12px 0;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  margin-bottom: 15px;
}
.form-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  padding-top: 4px;
}
.done-text {
  color: #909399;
  font-size: 13px;
}
.pick-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  background: #fafafa;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  padding: 10px 12px;
  margin-bottom: 12px;
  font-size: 13px;
  color: #606266;
}
.demand-ok {
  color: #67c23a;
}
.demand-warn {
  color: #e6a23c;
  font-weight: bold;
}
.pick-toolbar {
  margin-top: 12px;
  display: flex;
  align-items: center;
  gap: 12px;
}
.pick-hint {
  font-size: 12px;
  color: #909399;
}
.tracking-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.commit-preview {
  background: #fafafa;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  padding: 8px 12px;
  font-size: 13px;
  color: #606266;
}
.commit-item {
  display: flex;
  gap: 12px;
  line-height: 26px;
}
.commit-label {
  flex: 0 0 56px;
  color: #909399;
}
</style>
