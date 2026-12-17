import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import ErrorIcon from '@mui/icons-material/Error'
import WarningIcon from '@mui/icons-material/Warning'
import { Box, Card, CardActionArea, CardContent, Chip, Stack, Typography } from '@mui/material'
import { alpha } from '@mui/material/styles'
import type { Check, CheckCount } from '../api/types.ts'
import { useI18n } from '../i18n/context.ts'
import { summarize } from './summary.ts'
import type { CheckResult, CheckStatus } from './summary.ts'

const STATUS_COLOR: Record<CheckStatus, 'success' | 'warning' | 'error'> = {
  ok: 'success',
  warning: 'warning',
  error: 'error',
}

/** A small icon in the count badge, so the number stays the badge's main content. */
const BADGE_SX = { '& .MuiChip-icon': { fontSize: 14 } }

export interface CheckCardProps extends CheckResult {
  selected: boolean
  onClick(): void
}

/**
 * One check's result. It has no state and loads nothing: everything comes in as props, so an
 * animated summary can render the same card for each check.
 */
export function CheckCard({ check, errors, warnings, status, selected, onClick }: CheckCardProps) {
  const { t, messages } = useI18n()
  const color = STATUS_COLOR[status]
  const Icon = status === 'ok' ? CheckCircleIcon : status === 'warning' ? WarningIcon : ErrorIcon
  const errorLabel = t(errors === 1 ? 'badgeErrorsOne' : 'badgeErrorsMany', { count: errors })
  const warningLabel = t(warnings === 1 ? 'badgeWarningsOne' : 'badgeWarningsMany', {
    count: warnings,
  })
  return (
    <Card
      data-testid={`check-${check}`}
      data-status={status}
      sx={(theme) => ({
        height: '100%',
        borderTop: `4px solid ${theme.palette[color].main}`,
        outline: selected ? `2px solid ${theme.palette.primary.main}` : 'none',
        bgcolor: selected ? alpha(theme.palette.primary.main, 0.04) : 'background.paper',
      })}
    >
      <CardActionArea
        onClick={onClick}
        aria-pressed={selected}
        sx={{ height: '100%', display: 'flex', alignItems: 'stretch' }}
      >
        <CardContent sx={{ flexGrow: 1, minWidth: 0 }}>
          <Stack direction="row" spacing={1} sx={{ mb: 1.5, alignItems: 'center', minWidth: 0 }}>
            <Icon color={color} fontSize="small" />
            {/* Titles may wrap; equal grid rows keep every card the same height. */}
            <Typography variant="subtitle2" sx={{ fontWeight: 600, minWidth: 0, lineHeight: 1.3 }}>
              {messages.checks[check]}
            </Typography>
          </Stack>
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
            {errors > 0 && (
              <Chip
                size="small"
                color="error"
                icon={<ErrorIcon />}
                label={errors}
                aria-label={errorLabel}
                title={errorLabel}
                sx={BADGE_SX}
              />
            )}
            {warnings > 0 && (
              <Chip
                size="small"
                color="warning"
                icon={<WarningIcon />}
                label={warnings}
                aria-label={warningLabel}
                title={warningLabel}
                sx={BADGE_SX}
              />
            )}
            {status === 'ok' && (
              <Chip size="small" color="success" variant="outlined" label={t('summaryNone')} />
            )}
          </Stack>
        </CardContent>
      </CardActionArea>
    </Card>
  )
}

/** The six check cards in check order; depends only on the job's issue summary. */
export function ValidationSummary({
  byCheck,
  selectedCheck,
  onSelect,
}: {
  byCheck: readonly CheckCount[]
  selectedCheck: Check | null
  onSelect(check: Check | null): void
}) {
  return (
    <Box
      sx={{
        display: 'grid',
        gap: 2,
        gridAutoRows: '1fr',
        gridTemplateColumns: { xs: 'repeat(2, 1fr)', md: 'repeat(3, 1fr)', lg: 'repeat(6, 1fr)' },
      }}
    >
      {summarize(byCheck).map((result) => (
        <CheckCard
          key={result.check}
          {...result}
          selected={selectedCheck === result.check}
          onClick={() => onSelect(selectedCheck === result.check ? null : result.check)}
        />
      ))}
    </Box>
  )
}
