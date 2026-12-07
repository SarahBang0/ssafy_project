import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { askQuestion } from '@/api/ai'
import { formatCollectedAt } from '@/utils/dateText'
import { pollQuestion } from '@/utils/aiPolling'

// AI 챗봇 상태 (FR-AI-01). 창을 닫아도 대화는 남고, 「대화 종료」나 다른 대상을 연결하면 비운다.
// 대상(target): { type: 'BID' | 'PRE_SPEC', no, title, summary }. 서버는 대상 없는 질문을 받지 않는다.
const BUSY_TEXT = '이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오'
const FAILED_TEXT = '답변하지 못했습니다. 잠시 후 다시 시도해 주십시오'

export const useChatStore = defineStore('chat', () => {
  const open = ref(false)
  const target = ref(null) // 지금 묻는 대상
  const pageTarget = ref(null) // 지금 화면의 대상 (상세 화면이 알려 준다)
  const messages = ref([])
  const pending = ref(false)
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
  }

  function connect(next) {
    if (!sameTarget(next, target.value)) reset()
    target.value = next
  }

  // 챗봇 버튼. 연결한 대상이 없으면 지금 화면의 대상을 연결한다.
  function show() {
    if (!target.value && pageTarget.value) connect(pageTarget.value)
    open.value = true
  }

  // 「AI와 분석하기」: 그 대상을 연결해 연다
  function showWith(next) {
    connect(next)
    open.value = true
  }

  function close() {
    open.value = false
  }

  // 「대화 종료」: 대화와 연결을 비우고 닫는다
  function end() {
    reset()
    target.value = null
    open.value = false
  }

  function disconnect() {
    reset()
    target.value = null
  }

  async function ask(text) {
    const question = text.trim()
    if (!question || pending.value || !target.value) return
    const current = ++generation
    const isActive = () => current === generation
    push({ role: 'user', text: question })
    pending.value = true
    try {
      const created = await askQuestion({
        targetType: target.value.type,
        targetNo: target.value.no,
        question,
      })
      if (!isActive()) return
      const result = await pollQuestion(created.questionId, { isActive })
      if (!result) return
      // 실패 문구는 서버가 주는 것을 그대로 쓴다 (FR-AI-01.9)
      if (result.status === 'FAILED') {
        push({ role: 'ai', text: result.errorMessage || FAILED_TEXT, error: true })
      } else {
        push({
          role: 'ai',
          text: result.answer,
          citations: result.citations ?? [],
          notices: [
            result.canceled ? '취소된 공고입니다' : null, // 정한 것 15번
            result.docNotice,
            result.notice,
            formatCollectedAt(result.collectedAt), // 실시간이 아닌 데이터의 기준 시각
          ].filter(Boolean),
        })
      }
    } catch (error) {
      if (!isActive()) return
      const busy = error?.code === 'AI_QUESTION_IN_PROGRESS'
      push({ role: 'ai', text: busy ? BUSY_TEXT : FAILED_TEXT, error: true })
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
    hasMessages: computed(() => messages.value.length > 0),
    show,
    showWith,
    close,
    end,
    disconnect,
    ask,
    stop,
  }
})
