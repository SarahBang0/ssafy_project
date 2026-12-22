<script setup>
import { computed, nextTick, ref, watch } from 'vue'

import { toConditionBadgeGroups } from '@/utils/conditionBadges'

// FR-MATCH-01.21 조건 배지: 저장한 맞춤 조건 6키를 종류별 묶음(이름 배지 + 값)으로 보인다 (정한 것 36~38번).
// FR-BID-01.64 3번: 묶음 이름(관심·제외·예산·분류)만 민트 배지이고 값은 글자로 띄어쓰기 간격만 두고 나열한다.
// 묶음과 묶음 사이에는 옅고 짧은 세로 작대기(읽기 프로그램에 안 읽힘)를 둔다. 맞춤 공고 줄과 입찰 현황 카드가 같은 모양이다.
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
  <div ref="root" class="condition-badges" data-testid="condition-badges">
    <!-- 목록을 왼쪽으로 한 칸(--bar-gap) 당기고 바깥을 잘라, 줄이 바뀔 때 줄 맨 앞 묶음의 작대기가 보이지 않게 한다 -->
    <div class="condition-badges__list">
      <div
        v-for="(group, index) in groups"
        :key="group.kind"
        class="condition-badges__group"
        :class="{ 'condition-badges__group--dimmed': group.dimmed }"
        :data-testid="`condition-group-${group.kind}`"
      >
        <span v-if="index > 0" class="condition-badges__bar" aria-hidden="true"></span>
        <span v-if="group.title" class="condition-badges__name text-caption">{{
          group.title
        }}</span>
        <span class="condition-badges__values">
          <span
            v-for="(value, valueIndex) in group.shown"
            :key="valueIndex"
            data-testid="condition-badge"
            class="condition-badges__value"
            :class="{
              'condition-badges__name': !group.title,
              'condition-badge--dimmed': group.dimmed,
            }"
          >
            {{ value }}
          </span>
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
          <span v-if="group.dimmed" class="d-sr-only">사전규격에는 적용되지 않습니다</span>
        </span>
      </div>
      <v-btn
        v-if="canCollapse"
        ref="collapseButton"
        data-testid="condition-collapse"
        class="condition-badges__button condition-badges__collapse"
        size="small"
        variant="outlined"
        @click="collapse"
      >
        접기
      </v-btn>
    </div>
  </div>
</template>

<style scoped>
/* 바깥은 가로로만 자른다(세로는 초점 링이 잘리지 않게 둔다). 목록은 --bar-gap만큼 왼쪽으로 당겨 놓는다:
   줄 맨 앞 묶음의 왼쪽 여백(작대기 자리)이 잘려 360처럼 줄이 바뀌는 곳에서도 줄 맨 앞에 작대기가 남지 않는다 */
/* FR-BID-01.64 바뀜 1: 덜 빽빽하게 묶음 사이 24 → 32, 줄 사이 8 → 12, 이름 배지 ↔ 값 8 → 10, 값 사이 12 → 16 */
.condition-badges {
  --bar-gap: 32px;
  overflow-x: clip;
  max-width: 100%;
}
.condition-badges__list {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 12px 0;
  margin-left: calc(var(--bar-gap) * -1);
}

.condition-badges__group {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 10px;
  max-width: 100%;
  min-width: 0;
  padding-left: var(--bar-gap);
}

/* 묶음 사이 작대기: 1px × 12px(값 글자 높이보다 짧게), 옅은 --border. 묶음 왼쪽 여백 한가운데 */
.condition-badges__bar {
  position: absolute;
  top: 6px;
  left: calc(var(--bar-gap) / 2);
  width: 1px;
  height: 12px;
  background: var(--border);
}

/* 묶음 이름 배지: 민트 바탕 · 청록 글자. 이름 없는 협상 묶음은 「제안서 평가만」이 같은 배지다 */
.condition-badges__name {
  flex: none;
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
  background: var(--teal-50);
  color: var(--accent-deep);
  font-weight: 500;
  white-space: nowrap;
}

/* 값: 배지가 아니라 글자. 띄어쓰기 간격만 두고, 긴 값은 줄바꿈해 360px에서도 가로로 넘치지 않는다 */
.condition-badges__values {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 6px 16px;
  min-width: 0;
}
.condition-badges__value {
  min-width: 0;
  max-width: 100%;
  color: var(--ink);
  font-size: var(--fs-small);
  line-height: 24px;
  overflow-wrap: anywhere;
}
.condition-badges__value.condition-badges__name {
  /* 이름 배지(text-caption 12px)와 같은 크기 */
  font-size: 12px;
  color: var(--accent-deep);
  white-space: nowrap;
}
/* 사전규격에 안 맞는 묶음은 이름 · 값 모두 흐리게 */
.condition-badges__group--dimmed .condition-badges__name,
.condition-badge--dimmed {
  opacity: 0.5;
}
/* 「+N」·「접기」: 값과 같은 높이의 테두리 버튼 */
.condition-badges__button {
  height: 24px;
  min-width: 0;
  padding: 0 8px;
  border-radius: 4px;
  text-transform: none;
}
.condition-badges__collapse {
  margin-left: var(--bar-gap);
}
</style>
