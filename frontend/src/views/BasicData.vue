<template>
  <div>
    <h2 class="page-header">基础资料</h2>

    <el-tabs v-model="activeTab" type="card">
      <el-tab-pane label="货品" name="product">
        <el-form :inline="true" class="query-form">
          <el-form-item label="状态">
            <el-select v-model="productQuery.enabled" clearable placeholder="全部" style="width:120px">
              <el-option label="启用" :value="true"></el-option>
              <el-option label="停用" :value="false"></el-option>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="el-icon-search" @click="loadProducts">查询</el-button>
          </el-form-item>
        </el-form>
        <el-table :data="products" border v-loading="productLoading" style="width:100%">
          <el-table-column prop="id" label="ID" width="80"></el-table-column>
          <el-table-column prop="sku" label="商品编码" min-width="130"></el-table-column>
          <el-table-column prop="name" label="商品名称" min-width="180"></el-table-column>
          <el-table-column prop="unit" label="单位" width="90"></el-table-column>
          <el-table-column label="状态" width="95">
            <template slot-scope="scope">
              <el-tag :type="scope.row.enabled ? 'success' : 'info'" size="small">{{ scope.row.enabled ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="创建时间" min-width="180"></el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="库位" name="location">
        <el-form :inline="true" class="query-form">
          <el-form-item label="状态">
            <el-select v-model="locationQuery.enabled" clearable placeholder="全部" style="width:120px">
              <el-option label="启用" :value="true"></el-option>
              <el-option label="停用" :value="false"></el-option>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="el-icon-search" @click="loadLocations">查询</el-button>
          </el-form-item>
        </el-form>
        <el-table :data="locations" border v-loading="locationLoading" style="width:100%">
          <el-table-column prop="id" label="ID" width="80"></el-table-column>
          <el-table-column prop="locationCode" label="库位编码" min-width="130"></el-table-column>
          <el-table-column prop="name" label="库位名称" min-width="180"></el-table-column>
          <el-table-column label="状态" width="95">
            <template slot-scope="scope">
              <el-tag :type="scope.row.enabled ? 'success' : 'info'" size="small">{{ scope.row.enabled ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="创建时间" min-width="180"></el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-alert
      class="tip"
      title="说明：货品与库位为基础主数据，当前后端仅提供查询接口；账目与启停由管理员在数据库侧维护。"
      type="info"
      :closable="false"
      show-icon
    ></el-alert>
  </div>
</template>

<script>
import { productApi, locationApi } from '../api'

export default {
  name: 'BasicData',
  data() {
    return {
      activeTab: 'product',
      products: [],
      locations: [],
      productLoading: false,
      locationLoading: false,
      productQuery: { enabled: '' },
      locationQuery: { enabled: '' }
    }
  },
  methods: {
    loadProducts() {
      this.productLoading = true
      const params = {}
      if (this.productQuery.enabled !== '') params.enabled = this.productQuery.enabled
      productApi.list(params).then(data => { this.products = data || [] })
        .catch(() => {}).finally(() => { this.productLoading = false })
    },
    loadLocations() {
      this.locationLoading = true
      const params = {}
      if (this.locationQuery.enabled !== '') params.enabled = this.locationQuery.enabled
      locationApi.list(params).then(data => { this.locations = data || [] })
        .catch(() => {}).finally(() => { this.locationLoading = false })
    }
  },
  created() {
    this.loadProducts()
    this.loadLocations()
    this.$store.dispatch('fetchProducts')
    this.$store.dispatch('fetchLocations')
  }
}
</script>

<style scoped>
.page-header { margin-bottom: 15px; font-size: 20px; }
.query-form { background: #fafafa; padding: 12px 12px 0; border: 1px solid #ebeef5; border-radius: 4px; margin-bottom: 15px; }
.tip { margin-top: 15px; }
</style>
