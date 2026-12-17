import { createTheme } from '@mui/material/styles'
import type { Shadows } from '@mui/material/styles'

const SYSTEM_FONT =
  'system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, "Noto Sans", sans-serif'

const softShadow = '0 1px 2px rgba(16, 24, 40, 0.06), 0 2px 8px rgba(16, 24, 40, 0.06)'
const raisedShadow = '0 4px 12px rgba(16, 24, 40, 0.08), 0 12px 32px rgba(16, 24, 40, 0.08)'

// MUI expects 25 shadow levels; low levels are soft, everything above 4 is the raised shadow.
const shadows = [
  'none',
  softShadow,
  softShadow,
  softShadow,
  softShadow,
  ...Array<string>(20).fill(raisedShadow),
] as Shadows

/** Neutral look: light grey canvas, white surfaces, one teal accent, large corner radius. */
export const theme = createTheme({
  palette: {
    primary: { main: '#0f766e' },
    success: { main: '#2e7d32' },
    warning: { main: '#ed6c02' },
    error: { main: '#d32f2f' },
    background: { default: '#f3f4f6', paper: '#ffffff' },
    text: { primary: '#1f2933', secondary: '#52606d' },
  },
  shape: { borderRadius: 12 },
  shadows,
  typography: {
    fontFamily: SYSTEM_FONT,
    h5: { fontWeight: 650 },
    h6: { fontWeight: 600 },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  components: {
    MuiCard: { defaultProps: { elevation: 1 } },
    MuiPaper: { styleOverrides: { rounded: { borderRadius: 16 } } },
    MuiButton: { defaultProps: { disableElevation: true } },
    MuiAppBar: {
      defaultProps: { elevation: 0, color: 'inherit' },
      styleOverrides: { root: { borderBottom: '1px solid rgba(16, 24, 40, 0.08)' } },
    },
    MuiChip: { styleOverrides: { root: { fontWeight: 500 } } },
  },
})
