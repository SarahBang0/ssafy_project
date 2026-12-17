<script setup>
// FR-WATCH-03.8 공통 확인 창. 부모가 v-model로 열고 닫는다. 제목·문구·버튼 글자는 props로 받는다.
// 「확인」은 confirm만 보낸다(닫는 것은 부모 몫: 요청 전에 닫을지 뒤에 닫을지 부모가 정한다).
// 「취소」·Esc·창 밖 클릭은 cancel을 보내고 닫는다. 닫히면 열기 전에 포커스가 있던 요소로 포커스를 돌려준다.
// busy(기본 false, FR-BOARD-01.11): true면 「확인」은 loading·disabled, 「취소」는 disabled, Esc·창 밖 클릭으로도 닫히지 않는다 (요청을 보내는 동안).
// error(기본 ''): 비어 있지 않으면 문구 아래에 빨간 글(role="alert")로 보인다. 기본값이면 지금과 똑같이 동작한다.
import { nextTick, useId, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  message: { type: String, default: '' },
  confirmText: { type: String, default: '확인' },
  cancelText: { type: String, default: '취소' },
  busy: { type: Boolean, default: false },
  error: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue', 'confirm', 'cancel'])

const titleId = useId()

let opener = null

// 창이 열리며 포커스가 옮겨 가기 전(watch는 화면 갱신 전에 돈다)에 열기 전 요소를 기억한다
watch(
  () => props.modelValue,
  async (open, wasOpen) => {
    if (open && !wasOpen) {
      opener = document.activeElement
    } else if (!open && wasOpen) {
      const target = opener
      opener = null
      await nextTick()
      if (target && target.isConnected) target.focus()
    }
  },
)

function cancel() {
  emit('cancel')
  emit('update:modelValue', false)
}

// v-dialog가 Esc·창 밖 클릭으로 닫으려 할 때만 false가 온다
function onModelUpdate(value) {
  if (!value && props.busy) return
  if (value) emit('update:modelValue', true)
  else cancel()
}
</script>

<template>
  <v-dialog
    :model-value="modelValue"
    max-width="480"
    :persistent="busy"
    :aria-labelledby="titleId"
    @update:model-value="onModelUpdate"
  >
    <v-card class="confirm-dialog pa-6">
      <h2 :id="titleId" class="text-h6 font-weight-bold mb-2">{{ title }}</h2>
      <p class="text-body-2 mb-4">{{ message }}</p>
      <p v-if="error" role="alert" class="text-body-2 text-error mb-4">{{ error }}</p>
      <div class="d-flex justify-end ga-2">
        <v-btn
          type="button"
          color="grey-darken-4"
          variant="outlined"
          :disabled="busy"
          @click="cancel"
        >
          {{ cancelText }}
        </v-btn>
        <v-btn
          type="button"
          color="primary"
          variant="flat"
          :disabled="busy"
          :loading="busy"
          @click="emit('confirm')"
        >
          {{ confirmText }}
        </v-btn>
      </div>
    </v-card>
  </v-dialog>
</template>

<style scoped>
/* 창(오버레이)은 .v-application 밖이라 사이트 규칙(낱말 단위 줄바꿈)을 여기서도 둔다 (FR-WATCH-03.11, REVIEW-04.8 창과 같다).
   띄어쓰기 없이 긴 글(업체명 등)은 칸 안에서 끊는다 */
.confirm-dialog {
  word-break: keep-all;
  overflow-wrap: break-word;
}
</style>
