import { alpha } from '@mui/material/styles'
import type { Theme } from '@mui/material/styles'

export type SheetRowMark = 'new' | 'changed' | 'removed'

const MARK_COLOR = { new: 'success', changed: 'warning', removed: 'error' } as const

/** Background of a marked row or cell; the legend uses the same tints. */
export function markBackground(mark: SheetRowMark) {
  return (theme: Theme) => alpha(theme.palette[MARK_COLOR[mark]].main, 0.12)
}
