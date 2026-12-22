import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { askQuestion } from '@/api/ai'
import { formatCollectedAt } from '@/utils/dateText'
import { pollQuestion } from '@/utils/aiPolling'

// AI 챗봇 상태 (FR-AI-01). 창을 닫아도 대화는 남고, 「대화 종료」나 다른 대상을 연결하면 비운다.
// 대상(target): { type: 'BID' | 'PRE_SPEC', no, title, summary }. 서버는 대상 없는 질문을 받지 않는다.
const BUSY_TEXT = '이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오'
// FR-AI-01.16: 사전규격은 「준비할 것 미리보기」를 만드는 동안 서버가 새 질문을 429로 받지 않는다 (화면은 입력을 막지 않는다)
const BUSY_TEXT_BY_TYPE = { PRE_SPEC: '준비할 것을 만드는 중입니다. 끝난 뒤 다시 물어 주십시오' }
// FR-AI-01.21: 자격 검사 AI 설명 때문에 막힌 429 (화면이 함께 쓰는 질문 한 자리를 설명이 차지한다)
const QUALIFYING_TEXT = '자격 검사 중입니다. 잠시 뒤 질문해 주십시오'
const FAILED_TEXT = '답변하지 못했습니다. 잠시 후 다시 시도해 주십시오'
// AI 답 아래 안내 한 줄 (#965). 사전규격은 공고문 대신 규격서다.
export const AI_NOTICE = {
  BID: 'AI가 찾은 내용입니다 · 공고문 원문을 확인해 주십시오',
  PRE_SPEC: 'AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오',
}

export const useChatStore = defineStore('chat', () => {
  const open = ref(false)
  const target = ref(null) // 지금 묻는 대상
  const pageTarget = ref(null) // 지금 화면의 대상 (상세 화면이 알려 준다)
  const messages = ref([])
  const pending = ref(false)
  // FR-AI-01.17: 창을 닫아 둔 사이 온 답. unread는 버튼 점, arrived는 짧은 알림을 다시 띄우는 신호(올 때마다 1 늘린다)
  const unread = ref(false)
  const arrived = ref(0)
  // FR-AI-01.21: anchor는 창 가운데를 맞출 뷰포트 좌표(없으면 오른쪽 아래), size는 사용자가 바꾼 축만 숫자(새로고침 전까지)
  const anchor = ref(null)
  const size = ref({ width: null, height: null })
  // FR-AI-01.21: 자격 검사 설명이 화면에서 도는 공고 번호 (BidQualification이 둔다)
  const explainingBidNo = ref(null)
  // 429가 누구 때문인지 questionId로 가른다. 상세를 떠나도 서버에서는 설명이 계속 돌 수 있어 여기서 기억한다
  const explainIds = new Set()
  const ownIds = new Set()
  let explainRequests = 0
  let generation = 0 // 중지·종료 뒤에 늦게 온 답은 버린다
  let sequence = 0

  const sameTarget = (a, b) => a?.type === b?.type && a?.no === b?.no

  function push(message) {
    messages.value.push({ id: ++sequence, ...message })
  }

  function reset() {
    generation += 1
    messages.value = []
    pending.value = false
    unread.value = false
  }

  function connect(next) {
    if (!sameTarget(next, target.value)) reset()
    target.value = next
  }

  // 챗봇 버튼. 연결한 대상이 없으면 지금 화면의 대상을 연결한다.
  function show() {
    if (!target.value && pageTarget.value) connect(pageTarget.value)
    anchor.value = null
    open.value = true
    unread.value = false
  }

  // 「AI와 분석하기」: 그 대상을 연결해 연다. at이 있으면 창 가운데를 그 자리에 둔다 (FR-AI-01.21)
  function showWith(next, at = null) {
    connect(next)
    anchor.value = at
    open.value = true
    unread.value = false
  }

  function close() {
    anchor.value = null
    open.value = false
  }

  // 「대화 종료」: 대화와 연결을 비우고 닫는다
  function end() {
    reset()
    target.value = null
    anchor.value = null
    open.value = false
  }

  function disconnect() {
    reset()
    target.value = null
  }

  async function ask(text) {
    const question = text.trim()
    if (!question || pending.value || !target.value) return
    push({ role: 'user', text: question })
    await send(question)
  }

  // 실패 안내의 「다시 시도」: 그 안내를 지우고 같은 질문을 다시 보낸다 (질문 말풍선은 이미 있다)
  async function retry(id) {
    const failed = messages.value.find((message) => message.id === id && message.failed)
    if (!failed || pending.value || !target.value) return
    messages.value = messages.value.filter((message) => message.id !== id)
    await send(failed.question)
  }

  // FR-AI-01.21 자격 검사 설명 요청(202)을 감싼다. 요청 중인지와 받은 questionId를 남기고 결과 · 오류는 그대로 돌려준다
  async function trackExplain(request) {
    explainRequests += 1
    try {
      const accepted = await request
      if (accepted?.questionId) explainIds.add(accepted.questionId)
      return accepted
    } finally {
      explainRequests -= 1
    }
  }

  // 429 문구. 번호를 모르면(받기 전이거나 없으면) 자격 검사 설명을 요청 중인지로 본다
  function busyText(error) {
    const id = error.details?.questionId
    if (explainIds.has(id) || (!ownIds.has(id) && explainRequests > 0)) return QUALIFYING_TEXT
    return BUSY_TEXT_BY_TYPE[target.value?.type] ?? BUSY_TEXT
  }

  // 실패는 답 말풍선이 아니라 실패 안내(failed)로 남기고 다시 보낼 질문을 같이 둔다 (#965)
  async function send(question) {
    const current = ++generation
    const isActive = () => current === generation
    pending.value = true
    try {
      const created = await askQuestion({
        targetType: target.value.type,
        targetNo: target.value.no,
        question,
      })
      ownIds.add(created.questionId)
      if (!isActive()) return
      const result = await pollQuestion(created.questionId, { isActive })
      if (!result) return
      // 실패 문구는 서버가 주는 것을 그대로 쓴다 (FR-AI-01.9)
      if (result.status === 'FAILED') {
        push({ role: 'ai', text: result.errorMessage || FAILED_TEXT, failed: true, question })
      } else {
        push({
          role: 'ai',
          text: result.answer,
          citations: result.citations ?? [],
          aiNotice: AI_NOTICE[target.value?.type] ?? AI_NOTICE.BID,
          notices: [
            result.canceled ? '취소된 공고입니다' : null, // 정한 것 15번
            result.docNotice,
            result.notice,
            formatCollectedAt(result.collectedAt), // 실시간이 아닌 데이터의 기준 시각
          ].filter(Boolean),
        })
        if (!open.value) {
          unread.value = true
          arrived.value += 1
        }
      }
    } catch (error) {
      if (!isActive()) return
      const busy = error?.code === 'AI_QUESTION_IN_PROGRESS'
      push({ role: 'ai', text: busy ? busyText(error) : FAILED_TEXT, failed: true, question })
    }
    pending.value = false
  }

  // 「답변 중지」: 서버에 취소 API가 없어 화면에서 기다리기만 그만둔다
  function stop() {
    if (!pending.value) return
    generation += 1
    pending.value = false
    push({ role: 'ai', text: '답변을 중지했습니다', error: true })
  }

  return {
    open,
    target,
    pageTarget,
    messages,
    pending,
    unread,
    arrived,
    anchor,
    size,
    explainingBidNo,
    trackExplain,
    hasMessages: computed(() => messages.value.length > 0),
    show,
    showWith,
    close,
    end,
    disconnect,
    ask,
    retry,
    stop,
  }
})
