<script setup>
// 구역 제목 줄: 제목 + (선택) 건수, 제목 바로 오른쪽 slot(title-end, FR-BID-03.22 자격 검사 도움말 아이콘), 줄 오른쪽 끝 slot
defineProps({
  title: { type: String, required: true },
  count: { type: Number, default: null },
  level: { type: Number, default: 2 },
})
</script>

<template>
  <div class="ui-section-head">
    <div class="ui-section-head__lead">
      <component :is="`h${level}`" class="ui-section-head__title">
        {{ title }}
        <span v-if="count !== null" class="ui-sub ui-num ml-1">{{
          count.toLocaleString('ko-KR')
        }}</span>
      </component>
      <slot name="title-end" />
    </div>
    <div class="ui-section-head__end">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.ui-section-head {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.ui-section-head__lead {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.ui-section-head__title {
  font-size: var(--fs-section);
  font-weight: 700;
}

.ui-section-head__end {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
