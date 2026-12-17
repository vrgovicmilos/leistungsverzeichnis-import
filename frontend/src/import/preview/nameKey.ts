/**
 * Names compared like the backend's NameKeys and the catalog's MySQL collation: Unicode root
 * collation, ignoring case but not accents ("Büro" = "büro", "Büro" ≠ "Buro"), on the trimmed,
 * NFC-normalized text. Browsers and Node implement Intl.Collator with ICU, like the backend.
 */
const collator = new Intl.Collator('und', { sensitivity: 'accent' })

export function normalizeName(name: string): string {
  return name.trim().normalize('NFC')
}

export function sameName(a: string, b: string): boolean {
  return collator.compare(normalizeName(a), normalizeName(b)) === 0
}

/**
 * Finds values by name with the collation above. Intl.Collator has no sort keys, so the names are
 * sorted once and looked up by binary search: O(log n) per lookup instead of a pairwise scan.
 */
export class NameLookup<T> {
  private readonly entries: { name: string; value: T }[]

  constructor(entries: Iterable<readonly [string, T]>) {
    this.entries = Array.from(entries, ([name, value]) => ({ name: normalizeName(name), value }))
    this.entries.sort((a, b) => collator.compare(a.name, b.name))
  }

  get(name: string): T | undefined {
    const key = normalizeName(name)
    let low = 0
    let high = this.entries.length - 1
    while (low <= high) {
      const mid = (low + high) >>> 1
      const order = collator.compare(this.entries[mid].name, key)
      if (order === 0) return this.entries[mid].value
      if (order < 0) low = mid + 1
      else high = mid - 1
    }
    return undefined
  }
}
