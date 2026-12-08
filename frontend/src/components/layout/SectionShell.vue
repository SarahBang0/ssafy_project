<script setup>
// 공고 · 입찰 관리 · 우리 회사 화면의 틀 (FR-MYPAGE-01.7, 확정 시안 B1 · C1 · E2, D-94 2절).
// 위에 묶음 머리띠(제목 · 한 줄 설명), 아래 md 이상은 LNB 200 + 본문, md 미만은 위쪽 탭 + 본문. 경로 줄은 없다.
// 상세 화면(공고 · 사전규격 · 기관)은 라우트에 section이 없어 이 틀을 쓰지 않는다.
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getConditions } from '@/api/companies'
import NavLink from '@/components/layout/NavLink.vue'
import SideNav from '@/components/layout/SideNav.vue'
import { useAuthStore } from '@/stores/auth'
import { toConditionBadgeGroups } from '@/utils/conditionBadges'
import { SECTIONS, sectionItems } from '@/utils/sectionNav'

const props = defineProps({
  section: { type: String, required: true },
})

const route = useRoute()
const auth = useAuthStore()
const { mdAndUp } = useDisplay()

const info = computed(() => SECTIONS[props.section])
const items = computed(() => sectionItems(props.section, route.path))
const groups = computed(() =>
  items.value.map((item) => ({
    key: item.key,
    title: item.label,
    to: item.to,
    selected: item.active,
  })),
)

// 입찰 관리 LNB 아래 「맞춤 조건 요약」 (C1). 조건이 있을 때만 보이고, 못 받으면 상자 없이 둔다.
const conditionLines = ref([])
const SUMMARY_TITLES = { include: '관심', exclude: '제외', budget: '예산' }
function toLines(conditions) {
  const groupsOf = toConditionBadgeGroups(conditions)
  const first = groupsOf
    .filter((g) => SUMMARY_TITLES[g.kind])
    .map((g) =>
      g.kind === 'budget'
        ? `${SUMMARY_TITLES.budget} ${g.values.join(' ')}`
        : `${SUMMARY_TITLES[g.kind]} ${g.values.length}`,
    )
  const category = groupsOf.find((g) => g.kind === 'category')
  const negotiation = groupsOf.some((g) => g.kind === 'negotiation')
  return [
    first.join(' · '),
    category ? `분류 ${category.values.join(', ')}` : '',
    negotiation ? '협상에 의한 계약만' : '',
  ].filter(Boolean)
}
watch(
  () => [props.section, auth.isLoggedIn],
  async ([section, loggedIn]) => {
    conditionLines.value = []
    if (section !== 'manage' || !loggedIn) return
    try {
      conditionLines.value = toLines(await getConditions())
    } catch {
      conditionLines.value = []
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="section-shell">
    <div class="section-shell__band">
      <p class="section-shell__title">{{ info.title }}</p>
      <p class="section-shell__desc">{{ info.description }}</p>
    </div>

    <div v-if="mdAndUp" class="section-shell__body d-flex">
      <SideNav :title="info.title" :groups="groups" class="flex-0-0">
        <template v-if="conditionLines.length" #footer>
          <div class="section-shell__box" data-testid="section-conditions">
            <p class="font-weight-bold mb-2">맞춤 조건 요약</p>
            <p v-for="line in conditionLines" :key="line" class="ui-sub">{{ line }}</p>
            <router-link to="/company/conditions" class="ui-link ui-sub d-inline-block mt-1">
              우리 회사에서 바꾸기 ›
            </router-link>
          </div>
        </template>
      </SideNav>
      <div class="section-shell__main">
        <slot />
      </div>
    </div>

    <template v-else>
      <nav :aria-label="info.title" class="section-shell__tabs d-flex">
        <NavLink
          v-for="item in items"
          :key="item.key"
          :to="item.to"
          :current="item.active ? 'page' : false"
          class="section-shell__tab"
          :class="{ 'section-shell__tab--active': item.active }"
        >
          {{ item.label }}
        </NavLink>
      </nav>
      <div
        class="section-shell__main section-shell__main--stacked"
        data-testid="section-main-stacked"
      >
        <slot />
      </div>
    </template>
  </div>
</template>

<style scoped>
.section-shell__band {
  padding: 28px var(--page-gutter) 30px;
  background: var(--bg);
}

.section-shell__title {
  font-size: 1.625rem;
  font-weight: 700;
  color: var(--ink);
}

.section-shell__desc {
  margin-top: 4px;
  font-size: 0.875rem;
  color: var(--sub);
}

.section-shell__body {
  gap: 40px;
  padding: 36px var(--page-gutter) 64px;
}

.section-shell__main {
  flex: 1 1 0;
  min-width: 0;
}

.section-shell__main--stacked {
  padding: 24px var(--page-gutter) 48px;
}

.section-shell__box {
  margin-top: 14px;
  padding: 16px 14px;
  font-size: 0.75rem;
  line-height: 1.8;
  border: 1px solid var(--line);
}

.section-shell__tabs {
  gap: 4px;
  padding-inline: var(--page-gutter);
  overflow-x: auto;
  border-bottom: 1px solid var(--line);
}

.section-shell__tab {
  flex: 0 0 auto;
  padding: 12px 10px;
  font-size: 0.875rem;
  color: var(--sub);
  text-decoration: none;
}

.section-shell__tab--active {
  font-weight: 700;
  color: var(--ink);
  box-shadow: inset 0 -2px 0 var(--ink);
}
</style>
