<template>
  <div>
    <h2 class="page-header">物流轨迹</h2>

    <el-form :inline="true" class="query-form">
      <el-form-item label="出库单">
        <el-select
          v-model="currentOutboundId"
          filterable
          clearable
          placeholder="选择已确认的出库单"
          style="width: 320px"
          @change="onOutboundChange"
        >
          <el-option
            v-for="o in pendingOutbounds"
            :key="o.id"
            :label="o.outboundNo + ' | ' + (o.trackingNo || '无运单号')"
            :value="o.id"
          ></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button icon="el-icon-refresh" @click="loadPending">刷新待推送列表</el-button>
      </el-form-item>
    </el-form>

    <el-alert
      class="tip"
      title="规则：状态按 已揽收 → 运输中 → 已签收 顺序推进，不能跳级；重复事件号按 id 去重；轨迹按事件时间倒序展示。"
      type="info"
      :closable="false"
      show-icon
    ></el-alert>

    <el-row :gutter="15" style="margin-top:15px">
      <el-col :span="10">
        <el-card shadow="never">
          <div slot="header"><span>运单信息</span></div>
          <div v-if="currentOutbound">
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item label="出库单号">{{ currentOutbound.outboundNo }}</el-descriptions-item>
              <el-descriptions-item label="运单号">{{ currentOutbound.trackingNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="关联订单">订单 #{{ currentOutbound.orderId }}</el-descriptions-item>
              <el-descriptions-item label="确认时间">{{ currentOutbound.confirmedAt || '-' }}</el-descriptions-item>
              <el-descriptions-item label="当前状态">
                <el-tag :type="lastStatusInfo.type" size="small">{{ lastStatusInfo.label }}</el-tag>
              </el-descriptions-item>
            </el-descriptions>

            <div class="push-area">
              <p class="push-title">模拟物流状态推进</p>
              <el-button
                v-if="nextStatus"
                type="primary"
                icon="el-icon-right"
                :loading="pushing"
                @click="pushNext"
              >推进到「{{ statusMeta[nextStatus].label }}」</el-button>
              <el-tag v-else type="success" size="medium">已签收，轨迹完结</el-tag>
            </div>

            <div v-if="lastEvent" class="idem-area">
              <el-button size="mini" icon="el-icon-copy-document" @click="pushDuplicate">重复推送上一事件（验证去重）</el-button>
              <div class="idem-tip">事件号：{{ lastEvent.externalEventId }}</div>
            </div>
          </div>
          <el-empty v-else description="请选择一个出库单"></el-empty>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card shadow="never">
          <div slot="header">
            <span>轨迹时间轴</span>
            <el-button style="float:right" size="mini" icon="el-icon-refresh" @click="loadTimeline">刷新</el-button>
          </div>
          <el-timeline v-if="events.length">
            <el-timeline-item
              v-for="e in events"
              :key="e.id"
              :timestamp="e.eventTime"
              placement="top"
              :color="statusMeta[e.status] ? statusMeta[e.status].color : '#909399'"
            >
              <el-card shadow="hover" size="small">
                <div class="event-row">
                  <span class="event-status">{{ statusMeta[e.status] ? statusMeta[e.status].label : e.status }}</span>
                  <el-tag size="mini" type="info">事件号 {{ e.externalEventId }}</el-tag>
                </div>
                <div class="event-meta">系统接收：{{ e.receivedAt || '-' }}</div>
              </el-card>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无物流轨迹"></el-empty>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { logisticsApi, outboundApi } from '../api'

const STATUS_META = {
  PICKED_UP: { label: '已揽收', type: 'primary', color: '#409EFF' },
  IN_TRANSIT: { label: '运输中', type: 'warning', color: '#E6A23C' },
  DELIVERED: { label: '已签收', type: 'success', color: '#67C23A' }
}
const STATUS_ORDER = ['PICKED_UP', 'IN_TRANSIT', 'DELIVERED']

export default {
  name: 'Logistics',
  data() {
    return {
      statusMeta: STATUS_META,
      pendingOutbounds: [],
      currentOutboundId: null,
      events: [],
      pushing: false
    }
  },
  computed: {
    currentOutbound() {
      return this.pendingOutbounds.find(o => o.id === this.currentOutboundId) || null
    },
    // 时间轴是倒序的，events[0] 即最新事件
    lastEvent() {
      return this.events.length ? this.events[0] : null
    },
    lastStatusInfo() {
      const s = this.lastEvent ? this.lastEvent.status : null
      return STATUS_META[s] || { label: '暂无轨迹', type: 'info' }
    },
    nextStatus() {
      const s = this.lastEvent ? this.lastEvent.status : null
      if (!s) return STATUS_ORDER[0]
      const i = STATUS_ORDER.indexOf(s)
      return i >= 0 && i < STATUS_ORDER.length - 1 ? STATUS_ORDER[i + 1] : null
    }
  },
  methods: {
    loadPending() {
      // 列出所有已确认出库单：既能查看历史轨迹，也能对尚无轨迹的单推进状态。
      outboundApi
        .list({ status: 'CONFIRMED' })
        .then(data => {
          this.pendingOutbounds = data || []
          // 若之前选中的单已不在列表则清空
          if (this.currentOutboundId && !this.pendingOutbounds.some(o => o.id === this.currentOutboundId)) {
            this.currentOutboundId = null
            this.events = []
          }
        })
        .catch(() => {})
    },
    onOutboundChange() {
      this.loadTimeline()
    },
    loadTimeline() {
      if (!this.currentOutboundId) {
        this.events = []
        return
      }
      logisticsApi
        .list(this.currentOutboundId)
        .then(data => {
          this.events = data || []
        })
        .catch(() => {})
    },
    // 生成事件时间：后端要求"不早于上一条"。
    // 若已有轨迹，直接在上一条时间基础上加 1 分钟，保证连续推进不会因时间相同/回退而失败。
    nextEventTime() {
      if (!this.lastEvent) {
        const now = new Date()
        const pad = n => String(n).padStart(2, '0')
        return now.getFullYear() + '-' + pad(now.getMonth() + 1) + '-' + pad(now.getDate()) +
          'T' + pad(now.getHours()) + ':' + pad(now.getMinutes()) + ':' + pad(now.getSeconds())
      }
      const last = new Date(this.lastEvent.eventTime.replace(' ', 'T'))
      last.setMinutes(last.getMinutes() + 1)
      const pad = n => String(n).padStart(2, '0')
      return last.getFullYear() + '-' + pad(last.getMonth() + 1) + '-' + pad(last.getDate()) +
        'T' + pad(last.getHours()) + ':' + pad(last.getMinutes()) + ':' + pad(last.getSeconds())
    },
    pushNext() {
      if (!this.nextStatus || !this.currentOutboundId) return
      this.pushing = true
      const payload = {
        externalEventId: 'EVT-' + this.currentOutboundId + '-' + this.nextStatus + '-' + Date.now(),
        outboundId: String(this.currentOutboundId),
        status: this.nextStatus,
        eventTime: this.nextEventTime()
      }
      logisticsApi
        .push(payload)
        .then(() => {
          this.$message.success('物流状态已推进到「' + STATUS_META[payload.status].label + '」')
          this.loadTimeline()
          // 签收后该单不再属于 pending，刷新列表
          if (payload.status === 'DELIVERED') this.loadPending()
        })
        .catch(() => {})
        .finally(() => {
          this.pushing = false
        })
    },
    pushDuplicate() {
      if (!this.lastEvent) return
      const payload = {
        externalEventId: this.lastEvent.externalEventId,
        outboundId: String(this.currentOutboundId),
        status: this.lastEvent.status,
        eventTime: this.lastEvent.eventTime.replace(' ', 'T').slice(0, 19)
      }
      logisticsApi
        .push(payload)
        .then(() => {
          this.$message.success('重复事件号推送成功（幂等，未产生新记录）')
          this.loadTimeline()
        })
        .catch(() => {})
    }
  },
  created() {
    this.loadPending()
  }
}
</script>

<style scoped>
.page-header { margin-bottom: 15px; font-size: 20px; }
.query-form { background: #fafafa; padding: 12px 12px 0; border: 1px solid #ebeef5; border-radius: 4px; }
.tip { margin-top: 15px; }
.push-area { margin-top: 20px; padding-top: 15px; border-top: 1px solid #ebeef5; }
.push-title { margin-bottom: 10px; font-size: 14px; font-weight: 500; }
.idem-area { margin-top: 15px; padding-top: 12px; border-top: 1px solid #ebeef5; }
.idem-tip { margin-top: 6px; font-size: 12px; color: #909399; }
.event-row { display: flex; align-items: center; gap: 10px; }
.event-status { font-weight: 500; }
.event-meta { margin-top: 6px; font-size: 12px; color: #909399; }
</style>
