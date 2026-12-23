<script setup>
// 밑줄 탭 (디자인 시안 v2 탭 377:4154: 선택은 검정 굵게 + 청록 밑줄, 나머지는 회색 보통). tabs: [{ key, label, count }] — count가 있으면 이름 뒤에 붙인다. 오른쪽 끝은 slot(end).
// FR-MYPAGE-01.34: sortRow는 slot(end)에 정렬 칸(UiSelect)을 두는 「탭 + 정렬 칸 한 줄」 모양이다 (기관 상세 · 관심 기업).
defineProps({
  tabs: { type: Array, required: true },
  modelValue: { type: String, required: true },
  label: { type: String, required: true },
  sortRow: { type: Boolean, default: false },
})
defineEmits(['update:modelValue'])
</script>

<template>
  <div class="ui-tabs" :class="{ 'ui-tabs--sort-row': sortRow }">
    <div role="tablist" :aria-label="label" class="ui-tabs__list">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        role="tab"
        class="ui-tabs__tab"
        :class="{ 'ui-tabs__tab--active': tab.key === modelValue }"
        :aria-selected="tab.key === modelValue"
        :data-tab="tab.key"
        @click="$emit('update:modelValue', tab.key)"
      >
        {{ tab.label }}
        <span v-if="tab.count !== undefined && tab.count !== null">{{ tab.count }}</span>
      </button>
    </div>
    <slot name="end" />
  </div>
</template>

<style scoped>
.ui-tabs {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-bottom: 1px solid var(--line);
}

.ui-tabs__list {
  display: flex;
  align-self: flex-end; /* FR-NOTI-02.12: 오른쪽 칸이 탭보다 높아도 탭은 줄 바닥에 붙는다 */
  gap: 29px;
  min-width: 0;
  overflow-x: auto;
  /* FR-MYPAGE-01.34: 가로 넘김 목록이 초점 테두리를 자르지 않게 한다 (PostCategoryChips와 같다. 겉 크기는 그대로) */
  margin: -4px;
  padding: 4px;
}

.ui-tabs__tab {
  position: relative;
  padding: 0 2px 14px;
  color: var(--mute);
  font-size: var(--fs-tab);
  font-weight: 500;
  white-space: nowrap;
}

.ui-tabs__tab--active {
  color: var(--ink);
  font-weight: 700;
}

.ui-tabs__tab:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
  border-radius: var(--radius-sm) var(--radius-sm) 0 0; /* 아래 모서리는 각지게: 탭 줄 선에 닿는 쪽이다 */
}

/* FR-NOTI-02.12: 고른 탭의 선은 양 끝이 둥글고, 고르면 헤더 메뉴 선(AppHeader)과 같이 펼쳐진다 (동작 줄이기면 바로).
   탭 줄 회색 선(1px)을 덮어 두 선의 아래 끝이 같다. 목록 안쪽 여백 4 안이라 잘리지 않는다 */
.ui-tabs__tab::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 3px;
  border-radius: 999px;
  background: var(--accent-strong);
  opacity: 0;
  transform: scaleX(0.6);
  transition:
    opacity 160ms var(--ease-menu),
    transform 160ms var(--ease-menu);
  pointer-events: none;
}

.ui-tabs__tab--active::after {
  opacity: 1;
  transform: scaleX(1);
}

@media (prefers-reduced-motion: reduce) {
  .ui-tabs__tab::after {
    transition: none;
    transform: none;
  }
}

/* FR-MYPAGE-01.34 (FR-REVIEW-06.6 10): 정렬 칸을 탭 줄 경계선에서 12px 띄운다.
   정렬 칸이 없는 탭에서도 같은 높이(칸 38 + 12 + 선 1)라 탭 줄이 움직이지 않는다 */
.ui-tabs--sort-row {
  min-height: 51px;
}

.ui-tabs--sort-row :deep(.ui-select) {
  margin-bottom: 12px;
}

/* FR-MYPAGE-01.34: 좁은 폭도 한 줄(칸 34 + 8 + 선 1)이다. 탭 사이를 좁히고 정렬 칸을 줄이며, 그래도 안 들어가면 탭 목록이 옆으로 밀린다.
   정렬 칸 규칙은 UiSelect의 테두리형 규칙보다 우선순위가 높게 쓴다 (번들 순서에 기대지 않는다) */
@media (max-width: 599.98px) {
  .ui-tabs--sort-row {
    min-height: 43px;
  }

  .ui-tabs--sort-row .ui-tabs__list {
    gap: 14px;
  }

  .ui-tabs--sort-row .ui-tabs__tab {
    padding-right: 0;
    padding-left: 0;
  }

  .ui-tabs--sort-row :deep(.ui-select) {
    margin-bottom: 8px;
  }

  .ui-tabs--sort-row :deep(.ui-select--outlined .ui-select__field) {
    height: 34px;
    padding: 0 6px 0 8px;
    font-size: 13px;
  }

  .ui-tabs--sort-row :deep(.ui-select--outlined .ui-select__chevron) {
    width: 14px;
    height: 14px;
  }

  /* 열린 목록은 칸보다 넓어도 되고 오른쪽 끝에 맞춘다 */
  .ui-tabs--sort-row :deep(.ui-select--outlined .ui-select__list) {
    right: 0;
    left: auto;
    width: max-content;
    min-width: 100%;
  }
}
</style>
