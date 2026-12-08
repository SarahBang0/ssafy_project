// 챗봇에 연결할 대상 (FR-AI-01). 요약의 금액·마감·D-day는 서버 값을 화면 규칙대로만 쓴다.
import { formatDday, formatExactTime } from './dateText'
import { formatPrice } from './moneyText'

function deadlineText(label, value, now) {
  const time = formatExactTime(value)
  if (!time) return null
  const dday = formatDday(value, now)
  const short = `${time.slice(5, 10).replace('.', '/')} ${time.slice(11)}`
  return `${label} ${short}${dday ? ` (${dday})` : ''}`
}

export function bidChatTarget(bid, now) {
  return {
    type: 'BID',
    no: bid.bidNoticeNo,
    title: bid.title,
    summary: [
      bid.demandAgencyName,
      formatPrice(bid.estimatedPrice, bid.budgetAmount),
      deadlineText('마감', bid.closeAt, now),
    ]
      .filter(Boolean)
      .join(' · '),
  }
}

export function preSpecChatTarget(preSpec, now) {
  return {
    type: 'PRE_SPEC',
    no: preSpec.preSpecNo,
    title: preSpec.title,
    summary: [
      preSpec.demandAgencyName,
      formatPrice(null, preSpec.budgetAmount),
      deadlineText('의견 마감', preSpec.opinionCloseAt, now),
    ]
      .filter(Boolean)
      .join(' · '),
  }
}
