<template>
  <div>
    <h2 class="page-header">库存流水</h2>

    <el-form :inline="true" class="query-form">
      <el-form-item label="库存">
        <el-select v-model="query.inventoryId" clearable filterable placeholder="全部库存" style="width:210px">
          <el-option v-for="inv in inventoryOptions" :key="inv.id" :label="inventoryLabel(inv)" :value="inv.id"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.movementType" clearable placeholder="全部类型" style="width:130px">
          <el-option label="入库" value="IN"></el-option>
          <el-option label="出库" value="OUT"></el-option>
          <el-option label="盘点" value="COUNT"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" @click="loadData">查询</el-button>
        <el-button icon="el-icon-refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="list" border v-loading="loading" style="width:100%">
      <el-table-column prop="id" label="ID" width="70"></el-table-column>
      <el-table-column label="库存" min-width="180">
        <template slot-scope="scope">库存 #{{ scope.row.inventoryId }}</template>
      </el-table-column>
      <el-table-column label="类型" width="95">
        <template slot-scope="scope">
          <el-tag :type="typeInfo(scope.row.movementType).type" size="small">{{ typeInfo(scope.row.movementType).label }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="变化量" width="100">
        <template slot-scope="scope">
          <span :class="scope.row.deltaQty > 0 ? 'plus' : 'minus'">
            {{ scope.row.deltaQty > 0 ? '+' : '' }}{{ scope.row.deltaQty }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="beforeQty" label="变动前" width="95"></el-table-column>
      <el-table-column prop="afterQty" label="变动后" width="95"></el-table-column>
      <el-table-column label="来源" min-width="150">
        <template slot-scope="scope">{{ sourceLabel(scope.row) }}</template>
      </el-table-column>
      <el-table-column prop="operatorId" label="操作人ID" width="100"></el-table-column>
      <el-table-column prop="occurredAt" label="发生时间" min-width="180"></el-table-column>
    </el-table>

    <el-alert
      class="tip"
      title="说明：库存流水记录每一次库存变动，遵循「变动后 = 变动前 + 变化量」，按发生时间倒序。"
      type="info"
      :closable="false"
      show-icon
    ></el-alert>
  </div>
</template>

<script>
import { movementApi, inventoryApi } from '../api'

const TYPE_MAP = {
  IN: { label: '入库', type: 'success' },
  OUT: { label: '出库', type: 'danger' },
  COUNT: { label: '盘点', type: 'warning' }
}

export default {
  name: 'Movement',
  data() {
    return {
      loading: false,
      list: [],
      query: { inventoryId: null, movementType: '' },
      inventoryOptions: []
    }
  },
  methods: {
    productLabel(id) { return this.$store.getters.productLabel(id) },
    locationLabel(id) { return this.$store.getters.locationLabel(id) },
    inventoryLabel(inv) {
      return '库存#' + inv.id + ' | ' + this.productLabel(inv.productId) + ' | ' + this.locationLabel(inv.locationId)
    },
    typeInfo(t) { return TYPE_MAP[t] || { label: t || '-', type: 'info' } },
    sourceLabel(row) {
      if (row.inboundLineId != null) return '入库明细 #' + row.inboundLineId
      if (row.outboundId != null) return '出库单 #' + row.outboundId
      if (row.countId != null) return '盘点单 #' + row.countId
      return '-'
    },
    loadData() {
      this.loading = true
      const params = {}
      if (this.query.inventoryId != null) params.inventoryId = this.query.inventoryId
      if (this.query.movementType) params.movementType = this.query.movementType
      movementApi.list(params).then(data => { this.list = data || [] })
        .catch(() => {}).finally(() => { this.loading = false })
    },
    resetQuery() { this.query = { inventoryId: null, movementType: '' }; this.loadData() }
  },
  created() {
    this.$store.dispatch('fetchProducts')
    this.$store.dispatch('fetchLocations')
    inventoryApi.list().then(data => { this.inventoryOptions = data || [] }).catch(() => {})
    this.loadData()
  }
}
</script>

<style scoped>
.page-header { margin-bottom: 15px; font-size: 20px; }
.query-form { background: #fafafa; padding: 12px 12px 0; border: 1px solid #ebeef5; border-radius: 4px; margin-bottom: 15px; }
.tip { margin-top: 15px; }
.plus { color: #67c23a; font-weight: 500; }
.minus { color: #f56c6c; font-weight: 500; }
</style>
