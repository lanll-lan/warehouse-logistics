<template>
  <div>
    <h2 class="page-header">入库管理</h2>

    <el-form :inline="true" class="query-form">
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部状态" style="width:140px">
          <el-option label="草稿" value="DRAFT"></el-option>
          <el-option label="已确认" value="CONFIRMED"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" @click="loadData">查询</el-button>
        <el-button icon="el-icon-refresh" @click="resetQuery">重置</el-button>
        <el-button type="success" icon="el-icon-plus" @click="openCreate">新建入库单</el-button>
      </el-form-item>
    </el-form>

    <el-table
      :data="list"
      border
      v-loading="loading"
      row-key="id"
      :expand-row-keys="expandedKeys"
      style="width:100%"
    >
      <el-table-column type="expand">
        <template slot-scope="scope">
          <div class="line-area">
            <div class="line-head">
              <span>入库明细</span>
              <el-button
                v-if="scope.row.status === 'DRAFT'"
                type="primary"
                size="mini"
                icon="el-icon-plus"
                @click="openAddLine(scope.row)"
              >添加明细</el-button>
            </div>
            <el-table :data="lines[scope.row.id] || []" border size="mini">
              <el-table-column label="货品" min-width="180">
                <template slot-scope="s">{{ productLabel(s.row.productId) }}</template>
              </el-table-column>
              <el-table-column label="库位" min-width="160">
                <template slot-scope="s">{{ locationLabel(s.row.locationId) }}</template>
              </el-table-column>
              <el-table-column prop="quantity" label="入库数量" width="110"></el-table-column>
              <el-table-column label="操作" width="90" v-if="scope.row.status === 'DRAFT'">
                <template slot-scope="s">
                  <el-button type="text" size="mini" @click="removeLine(scope.row, s.row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="id" label="ID" width="70"></el-table-column>
      <el-table-column prop="inboundNo" label="入库单号" min-width="160"></el-table-column>
      <el-table-column prop="sourceName" label="入库来源" min-width="140"></el-table-column>
      <el-table-column label="状态" width="100">
        <template slot-scope="scope">
          <el-tag :type="scope.row.status === 'CONFIRMED' ? 'success' : 'info'" size="small">
            {{ scope.row.status === 'CONFIRMED' ? '已确认' : '草稿' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" min-width="175"></el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template slot-scope="scope">
          <el-button
            v-if="scope.row.status === 'DRAFT'"
            type="success"
            size="mini"
            :loading="confirmingId === scope.row.id"
            @click="confirmInbound(scope.row)"
          >确认入库</el-button>
          <span v-else class="done-text">已完成</span>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新建入库单 -->
    <el-dialog title="新建入库单" :visible.sync="createVisible" width="460px" @closed="resetCreateForm">
      <el-form :model="createForm" :rules="createRules" ref="createForm" label-width="90px">
        <el-form-item label="入库单号" prop="inboundNo">
          <el-input v-model="createForm.inboundNo" placeholder="如 IN20261204001"></el-input>
        </el-form-item>
        <el-form-item label="入库来源" prop="sourceName">
          <el-input v-model="createForm.sourceName" placeholder="如 供应商A"></el-input>
        </el-form-item>
      </el-form>
      <div slot="footer">
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">确 定</el-button>
      </div>
    </el-dialog>

    <!-- 添加明细 -->
    <el-dialog title="添加入库明细" :visible.sync="lineVisible" width="460px" @closed="resetLineForm">
      <el-form :model="lineForm" :rules="lineRules" ref="lineForm" label-width="90px">
        <el-form-item label="货品" prop="productId">
          <el-select v-model="lineForm.productId" placeholder="请选择货品" style="width:100%" filterable>
            <el-option v-for="p in productOptions" :key="p.id" :label="p.sku + ' ' + p.name" :value="p.id"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="库位" prop="locationId">
          <el-select v-model="lineForm.locationId" placeholder="请选择库位" style="width:100%" filterable>
            <el-option v-for="l in locationOptions" :key="l.id" :label="l.locationCode + ' ' + l.name" :value="l.id"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input-number v-model="lineForm.quantity" :min="1" :step="1" style="width:100%"></el-input-number>
        </el-form-item>
      </el-form>
      <div slot="footer">
        <el-button @click="lineVisible = false">取消</el-button>
        <el-button type="primary" :loading="addingLine" @click="submitLine">确 定</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import { inboundApi } from '../api'
import { currentUserId } from '../utils/auth'

export default {
  name: 'Inbound',
  data() {
    return {
      loading: false,
      list: [],
      query: { status: '' },
      lines: {},
      expandedKeys: [],
      confirmingId: null,
      createVisible: false,
      creating: false,
      createForm: this.emptyCreateForm(),
      createRules: {
        inboundNo: [{ required: true, message: '请输入入库单号', trigger: 'blur' }],
        sourceName: [{ required: true, message: '请输入入库来源', trigger: 'blur' }]
      },
      lineVisible: false,
      addingLine: false,
      currentInboundId: null,
      lineForm: this.emptyLineForm(),
      lineRules: {
        productId: [{ required: true, message: '请选择货品', trigger: 'change' }],
        locationId: [{ required: true, message: '请选择库位', trigger: 'change' }],
        quantity: [{ required: true, message: '请输入数量', trigger: 'change' }]
      }
    }
  },
  computed: {
    productOptions() { return this.$store.state.products || [] },
    locationOptions() { return this.$store.state.locations || [] }
  },
  methods: {
    productLabel(id) { return this.$store.getters.productLabel(id) },
    locationLabel(id) { return this.$store.getters.locationLabel(id) },
    emptyCreateForm() { return { inboundNo: '', sourceName: '' } },
    emptyLineForm() { return { productId: null, locationId: null, quantity: 1 } },
    loadData() {
      this.loading = true
      const params = {}
      if (this.query.status) params.status = this.query.status
      inboundApi.list(params).then(data => {
        this.list = data || []
        this.list.forEach(row => this.loadLines(row.id))
      }).catch(() => {}).finally(() => { this.loading = false })
    },
    resetQuery() { this.query = { status: '' }; this.loadData() },
    loadLines(id) {
      inboundApi.getLines(id).then(data => { this.$set(this.lines, id, data || []) }).catch(() => {})
    },
    openCreate() { this.createVisible = true },
    resetCreateForm() { this.createForm = this.emptyCreateForm(); if (this.$refs.createForm) this.$refs.createForm.resetFields() },
    submitCreate() {
      this.$refs.createForm.validate(valid => {
        if (!valid) return
        const createdBy = currentUserId()
        if (!createdBy) { this.$message.error('登录态异常，请重新登录'); return }
        this.creating = true
        inboundApi.createDraft({
          inboundNo: this.createForm.inboundNo,
          sourceName: this.createForm.sourceName,
          createdBy: String(createdBy)
        }).then(() => {
          this.$message.success('入库单创建成功')
          this.createVisible = false
          this.loadData()
        }).catch(() => {}).finally(() => { this.creating = false })
      })
    },
    openAddLine(row) { this.currentInboundId = row.id; this.lineVisible = true },
    resetLineForm() { this.lineForm = this.emptyLineForm(); if (this.$refs.lineForm) this.$refs.lineForm.resetFields() },
    submitLine() {
      this.$refs.lineForm.validate(valid => {
        if (!valid) return
        this.addingLine = true
        inboundApi.addLine(this.currentInboundId, {
          productId: String(this.lineForm.productId),
          locationId: String(this.lineForm.locationId),
          quantity: String(this.lineForm.quantity)
        }).then(() => {
          this.$message.success('明细已添加')
          this.lineVisible = false
          this.loadLines(this.currentInboundId)
        }).catch(() => {}).finally(() => { this.addingLine = false })
      })
    },
    removeLine(inbound, line) {
      this.$confirm('确定删除这条明细？', '提示', { type: 'warning' }).then(() => {
        inboundApi.removeLine(inbound.id, line.id).then(() => {
          this.$message.success('明细已删除')
          this.loadLines(inbound.id)
        }).catch(() => {})
      }).catch(() => {})
    },
    confirmInbound(row) {
      const lines = this.lines[row.id] || []
      if (!lines.length) { this.$message.warning('请先添加入库明细'); return }
      this.$confirm('确认入库？确认后库存将增加并写入流水。', '提示', { type: 'info' }).then(() => {
        this.confirmingId = row.id
        inboundApi.confirm(row.id).then(() => {
          this.$message.success('入库确认成功')
          this.loadData()
        }).catch(() => {}).finally(() => { this.confirmingId = null })
      }).catch(() => {})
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
.page-header { margin-bottom: 15px; font-size: 20px; }
.query-form { background: #fafafa; padding: 12px 12px 0; border: 1px solid #ebeef5; border-radius: 4px; margin-bottom: 15px; }
.line-area { padding: 10px 20px; background: #fafafa; }
.line-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; font-weight: 500; }
.done-text { color: #909399; font-size: 13px; }
</style>
