/** A cell as read-excel-file returns it; dates only appear in columns outside the contract. */
export type CellValue = string | number | boolean | Date | null
export type SheetRows = CellValue[][]

/** The file can't be read in the browser, or has no tab with the issue's sheet name. */
export class SheetUnreadableError extends Error {}

interface FileEntry {
  bytes: Promise<Uint8Array>
  names?: Promise<string[]>
  sheets: Map<string, Promise<SheetRows>>
}

// One entry per uploaded file: a new upload is a new File, and the old entry is collected with it.
const cache = new WeakMap<Blob, FileEntry>()

function entryFor(file: Blob): FileEntry {
  let entry = cache.get(file)
  if (!entry) {
    entry = {
      bytes: file.arrayBuffer().then((buffer) => new Uint8Array(buffer)),
      sheets: new Map(),
    }
    cache.set(file, entry)
  }
  return entry
}

/** Sheet names from xl/workbook.xml; only that entry of the zip is inflated. */
async function readSheetNames(bytes: Uint8Array): Promise<string[]> {
  const { unzipSync, strFromU8 } = await import('fflate')
  const files = unzipSync(bytes, { filter: (f) => f.name === 'xl/workbook.xml' })
  const xml = files['xl/workbook.xml']
  if (!xml) throw new SheetUnreadableError('xl/workbook.xml missing')
  const doc = new DOMParser().parseFromString(strFromU8(xml), 'application/xml')
  return Array.from(doc.getElementsByTagName('sheet'), (s) => s.getAttribute('name') ?? '')
}

function sameSheet(a: string, b: string): boolean {
  return a.trim().toLowerCase() === b.trim().toLowerCase()
}

/**
 * The rows of the tab whose name matches `sheet` like the backend matches it (trimmed, ignoring
 * case). Bytes, names and each sheet are read once per file; a failure is cached too, so it is
 * not retried on every click.
 */
export function readFileSheet(file: Blob, sheet: string): Promise<SheetRows> {
  const entry = entryFor(file)
  const key = sheet.trim().toLowerCase()
  let rows = entry.sheets.get(key)
  if (!rows) {
    rows = (async () => {
      try {
        const bytes = await entry.bytes
        entry.names ??= readSheetNames(bytes)
        const name = (await entry.names).find((n) => sameSheet(n, sheet))
        if (name === undefined) throw new SheetUnreadableError(`no sheet ${sheet}`)
        const { readSheet } = await import('read-excel-file/browser')
        return (await readSheet(bytes, name, { trim: false })) as SheetRows
      } catch (e) {
        throw e instanceof SheetUnreadableError ? e : new SheetUnreadableError(String(e))
      }
    })()
    entry.sheets.set(key, rows)
  }
  return rows
}

/** 0 → A, 25 → Z, 26 → AA. */
export function columnLetter(index: number): string {
  let letters = ''
  for (let n = index + 1; n > 0; n = Math.floor((n - 1) / 26)) {
    letters = String.fromCharCode(65 + ((n - 1) % 26)) + letters
  }
  return letters
}

/** A → 0, AA → 26. */
export function columnIndex(letter: string): number {
  let n = 0
  for (const c of letter.toUpperCase()) n = n * 26 + (c.charCodeAt(0) - 64)
  return n - 1
}

/** The cell's text as the sheet shows it, without number or date formats. */
export function cellText(value: CellValue): string {
  if (value === null) return ''
  if (typeof value === 'boolean') return value ? 'TRUE' : 'FALSE'
  if (value instanceof Date) return value.toISOString().slice(0, 10)
  return String(value)
}
