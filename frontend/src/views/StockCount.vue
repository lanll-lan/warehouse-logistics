<template>
  <div>
    <h2 class="page-header">盘点管理</h2>

    <el-form :inline="true" class="query-form">
      <el-form-item label="库存">
        <el-select v-model="query.inventoryId" clearable filterable placeholder="全部库存" style="width:200px">
          <el-option v-for="inv in inventoryOptions" :key="inv.id" :label="inventoryLabel(inv)" :value="inv.id"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" @click="loadData">查询</el-button>
        <el-button icon="el-icon-refresh" @click="resetQuery">重置</el-button>
        <el-button type="success" icon="el-icon-plus" @click="openCreate">新建盘点</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="list" border v-loading="loading" style="width:100%">
      <el-table-column prop="id" label="ID" width="70"></el-table-column>
      <el-table-column prop="countNo" label="盘点编号" min-width="165"></el-table-column>
      <el-table-column label="库存" min-width="200">
        <template slot-scope="scope">库存 #{{ scope.row.inventoryId }}</template>
      </el-table-column>
      <el-table-column prop="systemQty" label="账面量" width="95"></el-table-column>
      <el-table-column prop="actualQty" label="实盘量" width="95"></el-table-column>
      <el-table-column label="差异" width="95">
        <template slot-scope="scope">
          <span :class="scope.row.actualQty - scope.row.systemQty === 0 ? '' : 'diff'">
            {{ scope.row.actualQty - scope.row.systemQty > 0 ? '+' : '' }}{{ scope.row.actualQty - scope.row.systemQty }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="reason" label="原因" min-width="130"></el-table-column>
      <el-table-column prop="countedAt" label="盘点时间" min-width="175"></el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template slot-scope="scope">
          <el-button type="success" size="mini" @click="submitCount(scope.row)">提交盘点</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-alert
      class="tip"
      title="说明：盘点提交时会核对库存版本号，若盘点期间库存被改动则拒绝提交并提示重新盘点。"
      type="info"
      :closable="false"
      show-icon
    ></el-alert>

    <!-- 新建盘点 -->
    <el-dialog title="新建盘点" :visible.sync="createVisible" width="500px" @closed="resetCreateForm">
      <el-form :model="createForm" :rules="createRules" ref="createForm" label-width="90px">
        <el-form-item label="盘点编号" prop="countNo">
          <el-input v-model="createForm.countNo" placeholder="如 SC20261204001"></el-input>
        </el-form-item>
        <el-form-item label="库存" prop="inventoryId">
          <el-select v-model="createForm.inventoryId" filterable placeholder="请选择库存" style="width:100%" @change="onInventoryChange">
            <el-option v-for="inv in inventoryOptions" :key="inv.id" :label="inventoryLabel(inv)" :value="inv.id"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="账面量">
          <span>{{ createForm.systemQty != null ? createForm.systemQty : '选择库存后显示' }}</span>
        </el-form-item>
        <el-form-item label="实盘量" prop="actualQty">
          <el-input-number v-model="createForm.actualQty" :min="0" :step="1" style="width:100%"></el-input-number>
        </el-form-item>
        <el-form-item label="原因" prop="reason">
          <el-input v-model="createForm.reason" placeholder="如 月度盘点"></el-input>
        </el-form-item>
      </el-form>
      <div slot="footer">
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">确 定</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import { stockCountApi, inventoryApi } from '../api'
import { currentUserId } from '../utils/auth'

export default {
  name: 'StockCount',
  data() {
    return {
      loading: false,
      list: [],
      query: { inventoryId: null },
      inventoryOptions: [],
      createVisible: false,
      creating: false,
      createForm: this.emptyCreateForm(),
      createRules: {
        countNo: [{ required: true, message: '请输入盘点编号', trigger: 'blur' }],
        inventoryId: [{ required: true, message: '请选择库存', trigger: 'change' }],
        actualQty: [{ required: true, message: '请输入实盘量', trigger: 'change' }],
        reason: [{ required: true, message: '请输入盘点原因', trigger: 'blur' }]
      }
    }
  },
  methods: {
    productLabel(id) { return this.$store.getters.productLabel(id) },
    locationLabel(id) { return this.$store.getters.locationLabel(id) },
    inventoryLabel(inv) {
      return '库存#' + inv.id + ' | ' + this.productLabel(inv.productId) + ' | ' + this.locationLabel(inv.locationId) + ' | 账面' + inv.quantity
    },
    emptyCreateForm() { return { countNo: '', inventoryId: null, actualQty: 0, reason: '', systemQty: null } },
    loadData() {
      this.loading = true
      const params = {}
      if (this.query.inventoryId != null) params.inventoryId = this.query.inventoryId
      stockCountApi.list(params).then(data => { this.list = data || [] })
        .catch(() => {}).finally(() => { this.loading = false })
    },
    resetQuery() { this.query = { inventoryId: null }; this.loadData() },
    openCreate() {
      this.createVisible = true
      inventoryApi.list().then(data => { this.inventoryOptions = data || [] }).catch(() => {})
    },
    onInventoryChange(id) {
      const inv = this.inventoryOptions.find(i => i.id === id)
      this.createForm.systemQty = inv ? inv.quantity : null
    },
    resetCreateForm() { this.createForm = this.emptyCreateForm(); if (this.$refs.createForm) this.$refs.createForm.resetFields() },
    submitCount(row) {
      this.$confirm('提交盘点「' + row.countNo + '」？提交时会核对库存版本，若期间库存被改动将被拒绝。', '提示', { type: 'info' }).then(() => {
        stockCountApi.submit(row.id).then(() => {
          this.$message.success('盘点提交成功，库存已按实盘量调整')
          this.loadData()
        }).catch(() => {})
      }).catch(() => {})
    },
    submitCreate() {
      this.$refs.createForm.validate(valid => {
        if (!valid) return
        const countedBy = currentUserId()
        if (!countedBy) { this.$message.error('登录态异常，请重新登录'); return }
        this.creating = true
        stockCountApi.create({
          countNo: this.createForm.countNo,
          inventoryId: String(this.createForm.inventoryId),
          actualQty: String(this.createForm.actualQty),
          reason: this.createForm.reason,
          countedBy: String(countedBy)
        }).then(() => {
          this.$message.success('盘点单创建成功')
          this.createVisible = false
          this.loadData()
        }).catch(() => {}).finally(() => { this.creating = false })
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
.page-header { margin-bottom: 15px; font-size: 20px; }
.query-form { background: #fafafa; padding: 12px 12px 0; border: 1px solid #ebeef5; border-radius: 4px; margin-bottom: 15px; }
.tip { margin-top: 15px; }
.diff { color: #f56c6c; font-weight: 500; }
</style>
