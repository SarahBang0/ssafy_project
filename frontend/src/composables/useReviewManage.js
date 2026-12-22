import { nextTick, onBeforeUnmount, ref } from 'vue'

import { deleteReview, getAgencyReviews } from '@/api/reviews'

// 리뷰 목록에서 내 리뷰 수정 · 삭제 (FR-REVIEW-06.6). 기관 리뷰 탭(ReviewTabView)과 「내 활동」 리뷰 탭(FR-MYPAGE-02.6)이 함께 쓴다.
// 목록에는 60자로 자른 summaryLine만 오므로 수정 창은 기관별 목록(GET /api/agencies/{agencyCode}/reviews)에서 원문을 찾아 연다.
// 줄은 ReviewListRow, 창(ReviewDialog · ConfirmDialog)은 화면이 둔다.
export const EDIT_FAILED = '리뷰 원문을 불러오지 못했습니다. 잠시 후 다시 시도하십시오'
const FIND_SIZE = 100

// root: 화면 뿌리 ref, titleSelector: 남은 줄이 없을 때 초점이 갈 제목, getItems: 지금 줄 목록, reload: 저장 · 삭제 뒤 다시 받기
export function useReviewManage({ root, titleSelector, getItems, reload }) {
  const loadingId = ref(null) // 원문을 받는 중인 reviewId
  const editFailedId = ref(null)
  const editTarget = ref(null) // { review, agencyCode, agencyName }
  const editOpen = ref(false)
  let editSeq = 0

  // 받는 중인 원문을 버린다 (늦게 온 응답으로 창을 열지 않는다). 이미 열린 창은 그대로 둔다
  function cancelEdit() {
    editSeq++
    loadingId.value = null
    editFailedId.value = null
  }
  onBeforeUnmount(cancelEdit)

  async function findReview(item, seq) {
    for (let page = 1; seq === editSeq; page++) {
      const body = await getAgencyReviews(item.agencyCode, {
        sort: 'latest',
        page,
        size: FIND_SIZE,
      })
      const found = body.items.find((review) => review.reviewId === item.reviewId)
      if (found) return found
      if (body.items.length === 0 || page * FIND_SIZE >= body.totalCount) break
    }
    return null
  }

  async function askEdit(item) {
    if (loadingId.value !== null) return
    cancelEdit()
    const seq = editSeq
    loadingId.value = item.reviewId
    let review = null
    try {
      review = await findReview(item, seq)
    } catch {
      // 아래에서 알린다
    }
    if (seq !== editSeq) return
    loadingId.value = null
    if (typeof review?.content !== 'string') {
      editFailedId.value = item.reviewId
      return
    }
    editTarget.value = { review, agencyCode: item.agencyCode, agencyName: item.agencyName }
    // 창을 먼저 붙인 뒤 열어야 닫을 때 초점이 「수정」 단추로 돌아온다
    await nextTick()
    editOpen.value = true
  }

  // 삭제 (FR-REVIEW-06.6 5번, 기관 상세 AgencyReviewList와 같다)
  const target = ref(null)
  const confirmMounted = ref(false)
  const confirmOpen = ref(false)
  const deleting = ref(false)
  const deleteError = ref('')
  // 삭제 뒤 초점 (FR-REVIEW-06.6 2차 10번): 지운 줄의 자리(0부터). 다음 목록을 받으면 한 번 쓰고 비운다
  let deletedIndex = null

  async function askDelete(item) {
    cancelEdit()
    target.value = item
    deleteError.value = ''
    confirmMounted.value = true
    await nextTick()
    confirmOpen.value = true
  }

  async function confirmDelete() {
    if (deleting.value) return
    deleting.value = true
    deleteError.value = ''
    try {
      await deleteReview(target.value.reviewId)
    } catch (error) {
      // 이미 지워진 리뷰는 지운 것과 같다
      if (error?.code !== 'REVIEW_NOT_FOUND') {
        deleting.value = false
        deleteError.value = '리뷰를 지우지 못했습니다'
        return
      }
    }
    deleting.value = false
    confirmOpen.value = false
    const index = getItems().findIndex((x) => x.reviewId === target.value.reviewId)
    deletedIndex = index === -1 ? null : index
    reload()
  }

  // 지워서 지금 쪽이 비었으면 갈 마지막 쪽 번호, 아니면 null
  function previousPage(body, page, size) {
    const lastPage = Math.ceil(body.totalCount / size)
    if (body.items.length > 0 || lastPage === 0 || lastPage >= page) return null
    // 지운 줄의 앞 줄은 앞 쪽의 맨 끝 줄이다
    if (deletedIndex !== null) deletedIndex = size - 1
    return lastPage
  }

  // 사용자가 쪽 · 탭 · 조건을 바꾸면 초점을 옮기지 않는다
  function forgetDeleted() {
    deletedIndex = null
  }

  // 지운 줄의 「삭제」 단추에 있던 초점을 그 자리에 온 줄의 기관 이름(마지막이었으면 앞 줄)으로, 줄이 없으면 제목으로 옮긴다
  async function restoreFocus() {
    if (deletedIndex === null) return
    const index = deletedIndex
    deletedIndex = null
    await nextTick()
    // 그 사이 다른 칸을 누른 사람의 초점은 뺏지 않는다
    if (!root.value || document.activeElement !== document.body) return
    const names = root.value.querySelectorAll('.review-tab__agency-name')
    const next = names[Math.min(index, names.length - 1)]
    ;(next ?? root.value.querySelector(titleSelector)).focus()
  }

  return {
    loadingId,
    editFailedId,
    editTarget,
    editOpen,
    askEdit,
    cancelEdit,
    confirmMounted,
    confirmOpen,
    deleting,
    deleteError,
    askDelete,
    confirmDelete,
    previousPage,
    forgetDeleted,
    restoreFocus,
  }
}
