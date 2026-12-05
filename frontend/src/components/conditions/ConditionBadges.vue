<script setup>
import { computed, nextTick, ref, watch } from 'vue'

import { toConditionBadgeGroups } from '@/utils/conditionBadges'

// FR-MATCH-01.21 조건 배지: 저장한 맞춤 조건 6키를 종류별 묶음(머리글 + 배지)으로 보인다 (정한 것 36~38번).
// 관심·제외·분류 묶음은 접힌 상태에서 앞 5개만 보이고, 더 있으면 묶음 끝에 「+N」이 붙는다.
// 펼침 상태는 컴포넌트 하나에 하나라 어느 「+N」을 눌러도 모든 묶음이 펼쳐진다. 이벤트는 올리지 않는다.
const props = defineProps({
  // GET /companies/me/conditions 응답 6키. 불러오기 전이면 null.
  conditions: { type: Object, default: null },
  // 흐리게 보일 배지 종류 (예: 사전규격에 적용 안 되는 ['category', 'negotiation'])
  dimmedKinds: { type: Array, default: () => [] },
})

const MAX_VISIBLE = 5
const MORE_LABELS = {
  include: '관심 키워드',
  exclude: '제외 키워드',
  category: '분류',
}

const expanded = ref(false)
const root = ref(null)
const collapseButton = ref(null)

// 묶음 계산은 한 번만 하고 화면 묶음(groups)과 「접기」 표시(canCollapse)가 같이 쓴다
const allGroups = computed(() => toConditionBadgeGroups(props.conditions))

const groups = computed(() =>
  allGroups.value.map((group) => {
    const collapsible = group.kind in MORE_LABELS
    const hidden =
      collapsible && !expanded.value ? Math.max(group.values.length - MAX_VISIBLE, 0) : 0
    return {
      ...group,
      shown: hidden > 0 ? group.values.slice(0, MAX_VISIBLE) : group.values,
      hidden,
      moreLabel: `${MORE_LABELS[group.kind]} ${group.values.length - MAX_VISIBLE}개 더 보기`,
      dimmed: props.dimmedKinds.includes(group.kind),
    }
  }),
)

// 펼친 뒤 「접기」는 마지막 묶음 뒤에 한 번, 접을 게 있었을 때만 보인다 (접힌 상태에서 「+N」이 하나라도 있었던 경우)
const canCollapse = computed(
  () =>
    expanded.value &&
    allGroups.value.some((group) => group.kind in MORE_LABELS && group.values.length > MAX_VISIBLE),
)

async function expand() {
  expanded.value = true
  await nextTick()
  collapseButton.value?.$el?.focus()
}

async function collapse() {
  expanded.value = false
  await nextTick()
  // 접은 뒤 화면에서 첫 「+N」으로 포커스를 보낸다
  root.value?.querySelector('[data-testid="condition-more"]')?.focus()
}

// 조건이 새로 오면 접힌 상태로 돌아간다
watch(
  () => props.conditions,
  () => {
    expanded.value = false
  },
)
</script>

<template>
  <div
    ref="root"
    class="condition-badges d-flex flex-wrap align-center ga-2"
    data-testid="condition-badges"
  >
    <div
      v-for="group in groups"
      :key="group.kind"
      class="condition-badges__group d-flex flex-wrap align-center ga-2"
      :data-testid="`condition-group-${group.kind}`"
    >
      <span v-if="group.title" class="text-caption text-medium-emphasis">{{ group.title }}</span>
      <v-chip
        v-for="(value, index) in group.shown"
        :key="index"
        data-testid="condition-badge"
        class="condition-badges__badge"
        :class="{
          'condition-badge--exclude': group.kind === 'exclude',
          'condition-badge--dimmed': group.dimmed,
        }"
        size="small"
        label
        color="grey-darken-3"
        variant="tonal"
      >
        {{ value }}
      </v-chip>
      <v-btn
        v-if="group.hidden > 0"
        data-testid="condition-more"
        class="condition-badges__button"
        size="small"
        variant="outlined"
        :aria-label="group.moreLabel"
        @click="expand"
      >
        +{{ group.hidden }}
      </v-btn>
      <span v-if="group.dimmed" class="d-sr-only">사전규격에는 적용 안 돼요</span>
    </div>
    <v-btn
      v-if="canCollapse"
      ref="collapseButton"
      data-testid="condition-collapse"
      class="condition-badges__button"
      size="small"
      variant="outlined"
      @click="collapse"
    >
      접기
    </v-btn>
  </div>
</template>

<style scoped>
.condition-badges__group {
  max-width: 100%;
  min-width: 0;
}
/* 긴 키워드는 배지 안에서 줄바꿈해 360px에서도 가로로 넘치지 않는다 (옛 요약 줄·KeywordField.vue와 같은 규칙) */
.condition-badges__badge {
  max-width: 100%;
  height: auto;
  min-height: 24px;
}
.condition-badges__badge :deep(.v-chip__content) {
  white-space: normal;
  min-width: 0;
}
.condition-badge--exclude {
  border: 1px dashed rgb(var(--v-theme-on-surface), 0.5);
}
.condition-badge--dimmed {
  opacity: 0.5;
}
/* 「+N」·「접기」: 배지와 같은 높이의 테두리 버튼 */
.condition-badges__button {
  height: 24px;
  min-width: 0;
  padding: 0 8px;
  border-radius: 4px;
  text-transform: none;
}
</style>
