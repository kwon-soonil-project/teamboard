<script setup lang="ts">
import { computed } from 'vue'
import { memberById } from '@/mocks/sample'

/** 팀원 아바타 묶음. 이름 첫 글자 + 팀원별 색. */
const props = withDefaults(defineProps<{ ids: number[]; size?: number }>(), { size: 24 })
const list = computed(() => props.ids.map((id) => memberById(id)).filter((m) => !!m))
</script>

<template>
  <span class="avatars">
    <el-tooltip v-for="m in list" :key="m.id" :content="m.name" placement="top">
      <el-avatar :size="size" :style="{ background: m.color }" class="avatars__item">
        {{ m.name.slice(1, 2) }}
      </el-avatar>
    </el-tooltip>
  </span>
</template>

<style scoped>
.avatars {
  display: inline-flex;
}
.avatars__item {
  border: 2px solid var(--tb-bg-surface);
  font-size: 11px;
}
.avatars__item + .avatars__item {
  margin-left: -6px;
}
</style>
