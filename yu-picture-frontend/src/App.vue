<template>
  <a-config-provider :locale="zhCN" :theme="antdTheme">
    <BasicLayout />
  </a-config-provider>
</template>

<script setup lang="ts">
import zhCN from 'ant-design-vue/es/locale/zh_CN'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
dayjs.locale('zh-cn')

import BasicLayout from '@/layouts/BasicLayout.vue'
import { antdTheme } from '@/styles/antd-theme'
</script>
