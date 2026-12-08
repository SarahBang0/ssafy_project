<script setup>
// FR-PRESPEC-02 「준비할 것 미리보기」 (와이어프레임 B4). 저장본이 있으면 바로 보이고, 없으면 만들기(로그인)를 누른다.
// 「고른 항목 체크리스트에 담기」는 2차에서 두지 않는다: 담기 요구사항(FR-PLAN-06)이 아직 정해지지 않았다 (12/08 예진, #921에서 코드도 뺌).
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getPreSpecChecklist, makePreSpecChecklist } from '@/api/preSpecs'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import { useAuthStore } from '@/stores/auth'
import { pollQuestion } from '@/utils/aiPolling'
import { formatExactTime } from '@/utils/dateText'

const CITE = /\s*\[근거\s*([\d,\s]+)\]/g

const props = defineProps({
  preSpecNo: { type: String, required: true },
})

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const phase = ref('loading') // 'loading' | 'ready' | 'error'
const checklist = ref(null)
const making = ref(false)
const makeError = ref('')
// 읽을 수 있는 규격서가 없으면 서버가 저장하지 않고 질문 결과로만 알려 준다 (정한 것 7번)
const docNotice = ref('')
let generation = 0

async function load() {
  const current = ++generation
  phase.value = 'loading'
  making.value = false
  makeError.value = ''
  docNotice.value = ''
  try {
    const body = await getPreSpecChecklist(props.preSpecNo)
    if (current !== generation) return
    checklist.value = body.checklist
    phase.value = 'ready'
  } catch {
    if (current === generation) phase.value = 'error'
  }
}
watch(() => props.preSpecNo, load, { immediate: true })
onBeforeUnmount(() => {
  generation += 1
})

function requireLogin() {
  if (auth.isLoggedIn) return false
  router.push({ path: '/login', query: { redirect: route.fullPath } })
  return true
}

async function make() {
  if (making.value || requireLogin()) return
  const current = generation
  const isActive = () => current === generation
  making.value = true
  makeError.value = ''
  docNotice.value = ''
  try {
    let body = await makePreSpecChecklist(props.preSpecNo)
    let notice = ''
    if (body.questionId) {
      const answer = await pollQuestion(body.questionId, { isActive })
      if (!answer) return
      if (answer.status === 'FAILED') throw new Error('failed')
      notice = answer.docNotice ?? ''
      // docNotice가 있으면 저장본이 없으므로 다시 읽지 않는다
      body = notice ? { checklist: null } : await getPreSpecChecklist(props.preSpecNo)
    }
    if (!isActive()) return
    checklist.value = body.checklist
    if (notice) docNotice.value = notice
    else if (!body.checklist) makeError.value = '만들지 못했습니다. 잠시 후 다시 시도하십시오'
  } catch (error) {
    if (!isActive()) return
    makeError.value =
      error?.code === 'AI_QUESTION_IN_PROGRESS'
        ? '다른 AI 질문에 답하는 중입니다. 끝난 뒤 다시 눌러 주십시오'
        : '만들지 못했습니다. 잠시 후 다시 시도하십시오'
  }
  making.value = false
}

const citations = computed(
  () => new Map((checklist.value?.citations ?? []).map((cite) => [cite.n, cite])),
)

// FR-PRESPEC-02.11: 근거 하나의 전체 글 (PDF 「파일 12쪽」 · HWP 「파일 > 목차 제목」, AI 서버 source_label과 같은 모양)
const PAGE = /^(p\.\s*\d+|\d+\s*쪽)$/
const fullSource = (cite) => {
  if (!cite.location) return cite.title ?? ''
  if (!cite.title) return cite.location
  return `${cite.title}${PAGE.test(cite.location) ? ' ' : ' > '}${cite.location}`
}
// 짧은 근거: 첫 근거의 쪽 · 목차에서 마지막 「 > 」 뒤 (없으면 문서 이름)
const shortSource = (cite) =>
  cite.location ? cite.location.split(' > ').at(-1).trim() : (cite.title ?? '')

// 「무엇 — 어떻게」: 첫 「 — 」 앞은 무엇, 뒤는 어떻게. 없으면 한 문장 그대로
const DASH = ' — '
function splitItem(text) {
  const at = text.indexOf(DASH)
  if (at <= 0) return { what: '', how: '', sentence: text }
  return { what: text.slice(0, at).trim(), how: text.slice(at + DASH.length).trim(), sentence: '' }
}

// 항목 글자의 「[근거 1]」을 떼어 근거로 보인다
function toRow(sectionName, raw, index) {
  const numbers = [...raw.matchAll(CITE)].flatMap((match) => match[1].split(',').map(Number))
  const cites = [...new Set(numbers)].map((n) => citations.value.get(n)).filter(Boolean)
  const full = [...new Set(cites.map(fullSource).filter(Boolean))]
  const short = cites.length ? shortSource(cites[0]) : ''
  return {
    key: `${sectionName}-${index}`,
    ...splitItem(raw.replace(CITE, ' ').replace(/\s+/g, ' ').trim()),
    short: short || '-',
    full,
    canOpen: full.length > 1 || (full.length === 1 && full[0] !== short),
  }
}

// FR-PRESPEC-02.11: 응답의 묶음(제출 서류 · 투입 인력 · 수행 실적)별 줄. 처음에는 항목이 있는 첫 묶음만 펼친다
const groups = computed(() =>
  (checklist.value?.sections ?? []).map((section, index) => ({
    key: `${index}-${section.name}`,
    name: section.name,
    rows: section.items.map((raw, i) => toRow(section.name, raw, i)),
  })),
)
const openGroups = ref(new Set())
watch(
  groups,
  (list) => {
    const first = list.find((group) => group.rows.length > 0) ?? list[0]
    openGroups.value = new Set(first ? [first.key] : [])
  },
  { immediate: true },
)
function toggleGroup(key) {
  const next = new Set(openGroups.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  openGroups.value = next
}
const openSources = ref(new Set())
function toggleSource(key) {
  const next = new Set(openSources.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  openSources.value = next
}
// 기준 시각은 만든 시각 (정한 것 6·11번)
const madeAtText = computed(() => formatExactTime(checklist.value?.madeAt))
</script>

<template>
  <section class="prep mt-8" aria-label="준비할 것 미리보기">
    <div class="d-flex flex-wrap align-center ga-2 mb-3">
      <h2 class="prep__title">준비할 것 미리보기</h2>
      <UiChip>AI</UiChip>
      <span class="text-caption ui-sub">사전규격서 기준 · 근거 쪽수를 확인하십시오</span>
    </div>

    <p v-if="phase === 'loading'" role="status" class="ui-sub">불러오는 중입니다</p>

    <div v-else-if="phase === 'error'" class="prep__empty">
      <p class="mb-3">준비할 것을 불러오지 못했습니다</p>
      <UiButton small @click="load">다시 시도</UiButton>
    </div>

    <div v-else-if="!checklist" class="prep__empty">
      <template v-if="making">
        <p role="status">AI가 사전규격서를 읽고 있습니다. 잠시 기다려 주십시오</p>
        <v-progress-linear indeterminate class="mt-3" aria-hidden="true" />
      </template>
      <template v-else>
        <!-- 만들기 실패는 결과처럼 보이지 않게 실패 안내 + 「다시 시도」다 (#965) -->
        <template v-if="makeError">
          <p role="alert" class="ui-danger mb-3">{{ makeError }}</p>
          <UiButton class="prep__make" @click="make">다시 시도</UiButton>
        </template>
        <template v-else>
          <p class="mb-3">아직 정리한 내용이 없습니다</p>
          <UiButton variant="primary" class="prep__make" @click="make">준비할 것 만들기</UiButton>
          <p v-if="docNotice" role="status" class="prep__doc-notice ui-sub mt-3">
            {{ docNotice }}
          </p>
        </template>
      </template>
    </div>

    <template v-else>
      <!-- FR-PRESPEC-02.11: 묶음마다 개수와 펴고 접기, 960 이상은 무엇 · 어떻게 · 근거 세 칸 -->
      <div v-for="group in groups" :key="group.key" class="prep__group">
        <h3 class="prep__group-head">
          <button
            type="button"
            class="prep__group-toggle"
            :aria-expanded="openGroups.has(group.key)"
            :aria-controls="`prep-group-${group.key}`"
            @click="toggleGroup(group.key)"
          >
            <span class="prep__group-name">{{ group.name }}</span>
            <span class="prep__group-count">{{ group.rows.length }}개</span>
            <v-icon
              :icon="openGroups.has(group.key) ? 'mdi-chevron-up' : 'mdi-chevron-down'"
              size="18"
              class="ml-auto"
              aria-hidden="true"
            />
          </button>
        </h3>
        <div v-show="openGroups.has(group.key)" :id="`prep-group-${group.key}`">
          <p v-if="group.rows.length === 0" class="prep__none ui-sub">찾은 항목이 없습니다</p>
          <table v-else class="prep__table" role="table" :aria-label="group.name">
            <colgroup>
              <col class="prep__col-what" />
              <col />
              <col class="prep__col-source" />
            </colgroup>
            <thead role="rowgroup">
              <tr role="row">
                <th scope="col" role="columnheader">무엇</th>
                <th scope="col" role="columnheader">어떻게</th>
                <th scope="col" role="columnheader">근거</th>
              </tr>
            </thead>
            <tbody role="rowgroup">
              <tr v-for="row in group.rows" :key="row.key" role="row" class="prep__row">
                <template v-if="row.what">
                  <th scope="row" role="rowheader" class="prep__what">{{ row.what }}</th>
                  <td role="cell" class="prep__how">{{ row.how }}</td>
                </template>
                <td v-else role="cell" colspan="2" class="prep__sentence">{{ row.sentence }}</td>
                <td role="cell" class="prep__source">
                  <button
                    v-if="row.canOpen"
                    type="button"
                    class="prep__source-toggle"
                    :aria-expanded="openSources.has(row.key)"
                    @click="toggleSource(row.key)"
                  >
                    {{ row.short }}
                  </button>
                  <span v-else>{{ row.short }}</span>
                  <ul v-if="openSources.has(row.key)" class="prep__source-full">
                    <li v-for="text in row.full" :key="text">{{ text }}</li>
                  </ul>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <p v-if="madeAtText" class="prep__made text-caption ui-sub mt-2">
        {{ madeAtText }}에 만든 내용입니다
      </p>
      <p v-if="checklist.notice" class="text-caption ui-sub mt-2">{{ checklist.notice }}</p>
      <p class="text-caption ui-sub mt-2">AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오</p>
    </template>
  </section>
</template>

<style scoped>
.prep__title {
  font-size: 1.125rem;
}

.prep__empty {
  padding: 24px 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  text-align: center;
}

/* FR-PRESPEC-02.11: 묶음 · 세 칸. 줄 간격 1.65 · 낱말 단위 줄바꿈 · 14px 이상 */
.prep__group {
  border-top: 2px solid var(--ink);
}

.prep__group + .prep__group {
  margin-top: 16px;
}

.prep__group-head {
  margin: 0;
  font-size: var(--fs-card-title);
}

.prep__group-toggle {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 12px 4px;
  text-align: left;
}

.prep__group-name {
  font-weight: 700;
}

.prep__group-count {
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 700;
}

.prep__none {
  padding: 8px 4px 16px;
  font-size: max(14px, var(--fs-small));
}

.prep__table {
  width: 100%;
  border-collapse: collapse;
  font-size: max(14px, var(--fs-body));
  line-height: 1.65;
  letter-spacing: 0;
  table-layout: fixed;
}

.prep__table :is(th, td) {
  padding: 12px;
  border-bottom: 1px solid var(--line);
  text-align: left;
  vertical-align: top;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.prep__table thead th {
  padding-block: 8px;
  border-top: 1px solid var(--line);
  background: var(--bg);
  color: var(--sub);
  font-size: var(--fs-meta);
  font-weight: 700;
}

.prep__col-what {
  width: 22%;
}

.prep__col-source {
  width: 20%;
}

.prep__what {
  font-weight: 700;
}

.prep__source {
  color: var(--sub);
  font-size: var(--fs-meta);
}

.prep__source-toggle {
  color: var(--accent-strong);
  font-weight: 700;
  text-align: left;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.prep__source-full {
  margin: 4px 0 0;
  padding: 0;
  list-style: none;
}

/* 960 미만: 무엇 · 어떻게 · 근거를 위아래로 */
@media (max-width: 959.98px) {
  .prep__table,
  .prep__table tbody,
  .prep__table tr,
  .prep__table :is(th, td) {
    display: block;
  }

  .prep__table colgroup {
    display: none;
  }

  .prep__table thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }

  .prep__row {
    padding: 12px 4px;
    border-bottom: 1px solid var(--line);
  }

  .prep__table .prep__row > :is(th, td) {
    padding: 0;
    border: 0;
  }

  .prep__table .prep__row > .prep__source {
    margin-top: 4px;
  }
}
</style>
