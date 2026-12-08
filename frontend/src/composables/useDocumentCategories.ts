import { ref, toValue, watch, type MaybeRefOrGetter } from 'vue'
import { categoryApi, categoryLabel, CATEGORY_LABELS, type CategoryOption } from '@/api/documents'

const defaults: CategoryOption[] = Object.entries(CATEGORY_LABELS).map(([code, name], i) => ({
  code,
  name,
  builtIn: true,
  sortOrder: i,
}))

/** 프로젝트가 속한 팀의 문서 카테고리. 불러오기 전·실패 시에는 기본 5개를 씁니다. */
export function useDocumentCategories(projectId: MaybeRefOrGetter<number>) {
  const categories = ref<CategoryOption[]>(defaults)

  async function load() {
    const id = toValue(projectId)
    if (!Number.isFinite(id)) return
    try {
      categories.value = await categoryApi.listForProject(id)
    } catch {
      categories.value = defaults
    }
  }
  watch(() => toValue(projectId), load, { immediate: true })

  return {
    categories,
    reload: load,
    label: (code: string) => categoryLabel(code, categories.value),
  }
}
