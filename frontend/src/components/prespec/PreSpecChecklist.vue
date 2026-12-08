<script setup>
// FR-PRESPEC-02 「준비할 것 미리보기」 (와이어프레임 B4). 저장본이 있으면 바로 보이고, 없으면 만들기(로그인)를 누른다.
// 「고른 항목 체크리스트에 담기」는 찜한 사전규격의 보드 카드 체크리스트에 한 개씩 더한다.
// 2차에서는 숨긴다: 담기 요구사항(FR-PLAN-06)이 아직 정해지지 않았다 (12/08 예진).
// 코드는 남겨 두고, 정해지면 화면에서 canAddToChecklist를 켠다.
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { addChecklistItem, getBoard } from '@/api/plans'
import { getPreSpecChecklist, makePreSpecChecklist } from '@/api/preSpecs'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiStatGrid from '@/components/ui/UiStatGrid.vue'
import { useAuthStore } from '@/stores/auth'
import { pollQuestion } from '@/utils/aiPolling'
import { formatExactTime } from '@/utils/dateText'

const TITLE_MAX = 100 // 보드 체크리스트 제목 제한
const CITE = /\s*\[근거\s*([\d,\s]+)\]/g

const props = defineProps({
  preSpecNo: { type: String, required: true },
  watched: { type: Boolean, default: false },
  // 체크박스와 「체크리스트에 담기」 버튼. FR-PLAN-06이 정해질 때까지 꺼 둔다 (위 주석)
  canAddToChecklist: { type: Boolean, default: false },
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
const selected = ref(new Set())
const adding = ref(false)
const message = ref('')
let generation = 0

async function load() {
  const current = ++generation
  phase.value = 'loading'
  making.value = false
  makeError.value = ''
  docNotice.value = ''
  message.value = ''
  selected.value = new Set()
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

// 항목 글자 끝의 「[근거 1]」을 떼어 근거 칸에 쪽수로 보인다
const rows = computed(() =>
  (checklist.value?.sections ?? []).flatMap((section) =>
    section.items.map((raw, index) => {
      const numbers = [...raw.matchAll(CITE)].flatMap((match) => match[1].split(',').map(Number))
      const sources = numbers
        .map((n) => citations.value.get(n))
        .filter(Boolean)
        .map((cite) => cite.location || cite.title)
      return {
        key: `${section.name}-${index}`,
        section: section.name,
        text: raw.replace(CITE, '').trim(),
        source: [...new Set(sources)].join(', ') || '-',
      }
    }),
  ),
)
// 기준 시각은 만든 시각 (정한 것 6·11번)
const madeAtText = computed(() => formatExactTime(checklist.value?.madeAt))
const counts = computed(() =>
  (checklist.value?.sections ?? []).map((section) => ({
    label: section.name,
    value: `${section.items.length}개`,
  })),
)

function toggle(key, on) {
  const next = new Set(selected.value)
  if (on) next.add(key)
  else next.delete(key)
  selected.value = next
  message.value = ''
}

async function addSelected() {
  if (adding.value || selected.value.size === 0 || requireLogin()) return
  if (!props.watched) {
    message.value = '먼저 찜하면 체크리스트에 담을 수 있습니다'
    return
  }
  const current = generation
  adding.value = true
  message.value = ''
  let added = 0
  try {
    const board = await getBoard()
    const card = board.items.find(
      (item) => item.targetType === 'PRE_SPEC' && item.preSpecNo === props.preSpecNo,
    )
    if (!card) throw new Error('no card')
    for (const row of rows.value.filter((item) => selected.value.has(item.key))) {
      await addChecklistItem(card.watchId, [...row.text].slice(0, TITLE_MAX).join(''))
      if (current !== generation) return
      added += 1
      toggle(row.key, false)
    }
    message.value = `${added}개를 체크리스트에 담았습니다`
  } catch {
    if (current !== generation) return
    message.value = added
      ? `${added}개를 담고 멈췄습니다. 남은 항목을 다시 담아 주십시오`
      : '담지 못했습니다. 잠시 후 다시 시도하십시오'
  } finally {
    adding.value = false
  }
}
</script>

<template>
  <section class="prep mt-8" aria-label="준비할 것 미리보기">
    <div class="d-flex flex-wrap align-center ga-2 mb-3">
      <h2 class="prep__title">준비할 것 미리보기</h2>
      <UiChip>AI</UiChip>
      <span class="text-caption ui-sub">사전규격서 기준 · 근거 쪽수를 확인하십시오</span>
      <UiButton
        v-if="canAddToChecklist && rows.length"
        variant="primary"
        small
        class="prep__add ml-auto"
        :disabled="selected.size === 0 || adding"
        :loading="adding"
        @click="addSelected"
      >
        고른 항목 체크리스트에 담기
      </UiButton>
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
        <p class="mb-3">아직 정리한 내용이 없습니다</p>
        <UiButton variant="primary" class="prep__make" @click="make">준비할 것 만들기</UiButton>
        <p v-if="docNotice" role="status" class="prep__doc-notice ui-sub mt-3">{{ docNotice }}</p>
        <p v-if="makeError" role="alert" class="ui-danger mt-3">{{ makeError }}</p>
      </template>
    </div>

    <template v-else>
      <UiStatGrid :items="counts" :columns="3" class="mb-3" />
      <p v-if="message" role="status" class="text-body-2 font-weight-bold mb-2">{{ message }}</p>
      <div class="ui-table-wrap">
        <table class="ui-table">
          <thead>
            <tr>
              <th v-if="canAddToChecklist" scope="col"><span class="d-sr-only">고르기</span></th>
              <th scope="col">구분</th>
              <th scope="col">준비할 것</th>
              <th scope="col">근거</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.key">
              <td v-if="canAddToChecklist">
                <input
                  type="checkbox"
                  :aria-label="`${row.text} 고르기`"
                  :checked="selected.has(row.key)"
                  :disabled="adding"
                  @change="toggle(row.key, $event.target.checked)"
                />
              </td>
              <td class="text-no-wrap">{{ row.section }}</td>
              <td>{{ row.text }}</td>
              <td>{{ row.source }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-if="madeAtText" class="prep__made text-caption ui-sub mt-2">
        {{ madeAtText }}에 만든 내용입니다
      </p>
      <p v-if="checklist.notice" class="text-caption ui-sub mt-2">{{ checklist.notice }}</p>
      <p class="text-caption ui-sub mt-2">
        AI가 사전규격서를 읽고 정리한 내용입니다 · 원문 쪽수를 꼭 확인해 주십시오
      </p>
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
</style>
