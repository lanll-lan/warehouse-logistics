import Vue from 'vue'
import Vuex from 'vuex'
import { getUser } from '../utils/auth'
import { productApi, locationApi } from '../api'

Vue.use(Vuex)

export default new Vuex.Store({
  state: {
    user: getUser(),
    // 商品 / 库位基础资料，由后端接口下发（WLS-08 起替代本地静态字典）
    products: [],
    locations: []
  },
  mutations: {
    SET_USER(state, user) {
      state.user = user
    },
    SET_PRODUCTS(state, products) {
      state.products = products || []
    },
    SET_LOCATIONS(state, locations) {
      state.locations = locations || []
    }
  },
  actions: {
    // 已加载过则直接复用缓存，避免每次切页面重复请求
    fetchProducts({ state, commit }) {
      if (state.products.length) return Promise.resolve(state.products)
      return productApi
        .list()
        .then(list => {
          commit('SET_PRODUCTS', list)
          return list
        })
        .catch(() => [])
    },
    fetchLocations({ state, commit }) {
      if (state.locations.length) return Promise.resolve(state.locations)
      return locationApi
        .list()
        .then(list => {
          commit('SET_LOCATIONS', list)
          return list
        })
        .catch(() => [])
    }
  },
  getters: {
    // 按 id 回显商品名：「编码 名称」，找不到回退 #id
    productLabel: state => id => {
      const p = state.products.find(x => x.id === id)
      return p ? `${p.sku} ${p.name}` : (id ? '#' + id : '-')
    },
    // 按 id 回显库位名：「编码 名称」，找不到回退 #id
    locationLabel: state => id => {
      const l = state.locations.find(x => x.id === id)
      return l ? `${l.locationCode} ${l.name}` : (id ? '#' + id : '-')
    }
  },
  modules: {}
})
