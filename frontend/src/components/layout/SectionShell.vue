<script setup>
// 공고 · 입찰 관리 · 우리 회사 화면의 틀 (FR-MYPAGE-01.7, 확정 시안 B1 · C1 · E2, D-94 2절).
// 위에 묶음 머리띠(제목 · 한 줄 설명 · 오른쪽 찰떡), 아래 md 이상은 LNB(--lnb-width) + 본문, md 미만은 위쪽 탭 + 본문. 경로 줄은 없다.
// 디자인 시안 v2 페이지 띠 377:4128 · LNB 377:4136 (FR-MYPAGE-01.9): 띠는 연한 회색 + 왼쪽 위 청록 빛, 찰떡은 꾸밈 그림(alt 없음).
// 상세 화면(공고 · 사전규격 · 기관)은 라우트에 section이 없어 이 틀을 쓰지 않는다.
import { computed, provide, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getConditions } from '@/api/companies'
import bandMascot from '@/assets/chaltteok/band-420.jpg'
import NavLink from '@/components/layout/NavLink.vue'
import SideNav from '@/components/layout/SideNav.vue'
import { useAuthStore } from '@/stores/auth'
import { toConditionBadgeGroups } from '@/utils/conditionBadges'
import { formatRole } from '@/utils/roleText'
import { SECTIONS, sectionItems } from '@/utils/sectionNav'
import { SECTION_CONDITIONS_KEY } from '@/utils/sectionShell'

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
let conditionsRequest = 0 // 마지막 요청 · 저장만 반영한다 (저장 뒤에 늦게 온 처음 응답이 덮지 않게)
watch(
  () => [props.section, auth.isLoggedIn],
  async ([section, loggedIn]) => {
    const requestId = ++conditionsRequest
    conditionLines.value = []
    if (section !== 'manage' || !loggedIn) return
    try {
      const conditions = await getConditions()
      if (requestId === conditionsRequest) conditionLines.value = toLines(conditions)
    } catch {
      if (requestId === conditionsRequest) conditionLines.value = []
    }
  },
  { immediate: true },
)
// 같은 묶음 안의 화면(입찰 현황 맞춤 조건 줄)이 조건을 저장하면 그 조건으로 상자를 바로 바꾼다 (#971 리뷰)
provide(SECTION_CONDITIONS_KEY, (conditions) => {
  if (props.section !== 'manage' || !auth.isLoggedIn) return
  conditionsRequest += 1
  conditionLines.value = toLines(conditions)
})
</script>

<template>
  <div class="section-shell">
    <div class="section-shell__band">
      <div class="section-shell__band-text">
        <p class="section-shell__title">{{ info.title }}</p>
        <p class="section-shell__desc">{{ info.description }}</p>
      </div>
      <img :src="bandMascot" alt="" class="section-shell__mascot" />
    </div>

    <div v-if="mdAndUp" class="section-shell__body d-flex">
      <SideNav :title="info.title" :groups="groups" class="flex-0-0">
        <!-- 마이페이지 LNB 아래 내 이름 · 역할 · 회사 (시안 v2 E1, FR-USER-03.16) -->
        <template v-if="section === 'mypage' && auth.member" #footer>
          <div class="section-shell__box" data-testid="section-me">
            <p class="section-shell__box-title">
              {{ auth.member.name }} · {{ formatRole(auth.member.role) }}
            </p>
            <p class="ui-sub">{{ auth.member.companyName }}</p>
          </div>
        </template>
        <!-- 우리 회사 LNB 아래 회사 이름 · 회사 화면 바로가기 (시안 v2 E4, FR-USER-03.16) -->
        <template v-else-if="section === 'company' && auth.member?.companyName" #footer>
          <div class="section-shell__box" data-testid="section-company">
            <p class="section-shell__box-title">{{ auth.member.companyName }}</p>
            <p v-if="auth.member.role !== 'OWNER'" class="ui-sub">대표만 고칠 수 있습니다</p>
            <router-link
              v-if="auth.member.companyId"
              :to="`/companies/${auth.member.companyId}`"
              class="ui-link ui-sub d-inline-block mt-1"
            >
              회사 화면에서 보기 ›
            </router-link>
          </div>
        </template>
        <template v-else-if="conditionLines.length" #footer>
          <div class="section-shell__box" data-testid="section-conditions">
            <p class="section-shell__box-title">맞춤 조건 요약</p>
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
  position: relative;
  display: flex;
  align-items: center;
  min-height: var(--band-h);
  padding: 20px var(--page-pad);
  overflow: hidden;
  background:
    radial-gradient(
      60% 160% at 0% 0%,
      var(--band-glow) 0%,
      var(--band-glow-mid) 60%,
      var(--band-glow-end) 100%
    ),
    var(--band-bg);
}

.section-shell__band-text {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.section-shell__title {
  font-size: var(--fs-band-title);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.section-shell__desc {
  margin-top: 5px;
  font-size: var(--fs-body);
  line-height: 1.5;
  color: var(--sub);
}

/* 찰떡: 1920 시안 기준 본문 오른쪽 끝에서 47 밖, 띠 위로 26 넘침 (흰 테두리는 곱하기 섞기로 지운다) */
.section-shell__mascot {
  position: absolute;
  top: calc(var(--band-mascot) * -0.123);
  right: calc(var(--page-pad) - var(--band-mascot) * 0.224);
  width: var(--band-mascot);
  height: var(--band-mascot);
  mix-blend-mode: multiply;
  pointer-events: none;
}

.section-shell__body {
  gap: var(--lnb-gap);
  padding: var(--section-top) var(--page-pad) 64px;
}

.section-shell__main {
  flex: 1 1 0;
  min-width: 0;
}

.section-shell__main--stacked {
  padding: 24px var(--page-pad) 48px;
}

.section-shell__box {
  margin-top: 17px;
  padding: 17px;
  font-size: var(--fs-meta);
  line-height: 1.8;
  color: var(--sub);
  background: var(--white);
  border: 1px solid var(--line);
}

.section-shell__box-title {
  margin-bottom: 6px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
}

.section-shell__tabs {
  gap: 4px;
  padding-inline: var(--page-pad);
  overflow-x: auto;
  background: var(--white);
  border-bottom: 1px solid var(--line);
}

.section-shell__tab {
  flex: 0 0 auto;
  padding: 12px 10px;
  font-size: var(--fs-tab);
  color: var(--mute);
  text-decoration: none;
}

.section-shell__tab--active {
  font-weight: 700;
  color: var(--ink);
  box-shadow: inset 0 -2px 0 var(--accent-strong);
}

/* 좁은 화면: 찰떡을 빼고 글만 (360에서 글과 겹치지 않게) */
@media (max-width: 959.98px) {
  .section-shell__mascot {
    display: none;
  }
}
</style>
