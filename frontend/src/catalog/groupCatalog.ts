import type { CatalogSnapshot, CategoryView, PerformanceTypeView } from '../api/types.ts'

export interface CategoryGroup extends CategoryView {
  performanceTypes: PerformanceTypeView[]
}

export interface AreaTypeGroup {
  name: string
  categories: CategoryGroup[]
  performanceTypeCount: number
}

const collator = new Intl.Collator('de', { sensitivity: 'base', numeric: true })

/** Categories by sort order (empty last), then name; performance types in catalog order. */
function compareCategories(a: CategoryView, b: CategoryView): number {
  if (a.sortOrder !== b.sortOrder) {
    if (a.sortOrder === null) return 1
    if (b.sortOrder === null) return -1
    return a.sortOrder - b.sortOrder
  }
  return collator.compare(a.name, b.name)
}

/**
 * The catalog as the overview shows it: area types in catalog order, each with its categories
 * and their performance types. References are by name, as the API returns them.
 */
export function groupCatalog(snapshot: CatalogSnapshot): AreaTypeGroup[] {
  const performanceTypesByCategory = new Map<string, PerformanceTypeView[]>()
  for (const performanceType of snapshot.performanceTypes) {
    const list = performanceTypesByCategory.get(performanceType.cleaningCategory) ?? []
    list.push(performanceType)
    performanceTypesByCategory.set(performanceType.cleaningCategory, list)
  }

  const categoriesByAreaType = new Map<string, CategoryGroup[]>()
  for (const category of [...snapshot.categories].sort(compareCategories)) {
    const list = categoriesByAreaType.get(category.cleaningAreaType) ?? []
    list.push({
      ...category,
      performanceTypes: performanceTypesByCategory.get(category.name) ?? [],
    })
    categoriesByAreaType.set(category.cleaningAreaType, list)
  }

  return snapshot.areaTypes.map((areaType) => {
    const categories = categoriesByAreaType.get(areaType.name) ?? []
    return {
      name: areaType.name,
      categories,
      performanceTypeCount: categories.reduce((sum, c) => sum + c.performanceTypes.length, 0),
    }
  })
}
