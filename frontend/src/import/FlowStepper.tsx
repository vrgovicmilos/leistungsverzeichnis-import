import CheckIcon from '@mui/icons-material/Check'
import PriorityHighIcon from '@mui/icons-material/PriorityHigh'
import { Box, Step, StepConnector, StepLabel, Stepper, Typography } from '@mui/material'
import type { StepIconProps } from '@mui/material'
import { alpha, styled } from '@mui/material/styles'
import { stepConnectorClasses } from '@mui/material/StepConnector'
import { ENTITY_TYPES } from '../api/types.ts'
import type { ImportJob } from '../api/types.ts'
import type { UiKey } from '../i18n/en.ts'
import { useI18n } from '../i18n/context.ts'
import type { I18n } from '../i18n/context.ts'
import { STEPS } from './importReducer.ts'
import type { Step as FlowStep } from './importReducer.ts'

const STEP_LABELS: Record<FlowStep, UiKey> = {
  upload: 'stepUpload',
  validation: 'stepValidation',
  preview: 'stepPreview',
  import: 'stepImport',
}

const ICON_SIZE = 38

/** The line between two steps; it takes the primary color up to the current step. */
const Connector = styled(StepConnector)(({ theme }) => ({
  [`& .${stepConnectorClasses.line}`]: {
    borderTopWidth: 3,
    borderRadius: 2,
    borderColor: theme.palette.divider,
  },
  [`&.${stepConnectorClasses.active} .${stepConnectorClasses.line}, &.${stepConnectorClasses.completed} .${stepConnectorClasses.line}`]:
    { borderColor: theme.palette.primary.main },
}))

/** Filled with a soft ring when active, a check when done, outlined when still ahead. */
function StepIcon({ active, completed, error, icon }: StepIconProps) {
  return (
    <Box
      sx={(theme) => {
        const color = error ? theme.palette.error.main : theme.palette.primary.main
        const filled = active || completed || error
        return {
          width: ICON_SIZE,
          height: ICON_SIZE,
          borderRadius: '50%',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          fontWeight: 600,
          fontSize: '1rem',
          bgcolor: filled ? color : 'background.paper',
          color: filled ? theme.palette.common.white : 'text.secondary',
          border: filled ? 'none' : `2px solid ${theme.palette.divider}`,
          boxShadow: active ? `0 0 0 5px ${alpha(color, 0.18)}` : 'none',
        }
      }}
    >
      {error ? (
        <PriorityHighIcon fontSize="small" />
      ) : completed ? (
        <CheckIcon fontSize="small" />
      ) : (
        icon
      )}
    </Box>
  )
}

function joinParts(parts: (string | null)[]) {
  return parts.filter(Boolean).join(' · ')
}

/** The short line under each step label, or null while the step's outcome is not known. */
function stepSummary(step: FlowStep, fileName: string | null, job: ImportJob | null, i18n: I18n) {
  const { t } = i18n
  switch (step) {
    case 'upload':
      return fileName
    case 'validation': {
      if (!job) return null
      const { errors, warnings } = job.issueSummary
      if (errors + warnings === 0) return t('summaryNone')
      return joinParts([
        errors > 0
          ? t(errors === 1 ? 'badgeErrorsOne' : 'badgeErrorsMany', { count: errors })
          : null,
        warnings > 0
          ? t(warnings === 1 ? 'badgeWarningsOne' : 'badgeWarningsMany', { count: warnings })
          : null,
      ])
    }
    case 'preview': {
      const preview = job?.preview
      if (!preview) return null
      const sum = (pick: (type: (typeof ENTITY_TYPES)[number]) => number) =>
        ENTITY_TYPES.reduce((total, type) => total + pick(type), 0)
      const created = sum((type) => preview[type].created.length)
      const updated = sum((type) => preview[type].updated.length)
      const removed = sum((type) => preview[type].removed.length)
      if (created + updated + removed === 0) return t('stepNoChanges')
      return joinParts([
        created > 0 ? t('stepCreated', { count: created }) : null,
        updated > 0 ? t('stepUpdated', { count: updated }) : null,
        removed > 0 ? t('stepRemoved', { count: removed }) : null,
      ])
    }
    case 'import':
      return null
  }
}

export function FlowStepper({
  activeStep,
  fileName,
  job,
}: {
  activeStep: number
  fileName: string | null
  job: ImportJob | null
}) {
  const i18n = useI18n()
  return (
    <Stepper activeStep={activeStep} connector={<Connector />} sx={{ py: 1.5 }}>
      {STEPS.map((step) => {
        const summary = stepSummary(step, fileName, job, i18n)
        const error = step === 'validation' && job?.status === 'INVALID'
        return (
          <Step key={step}>
            <StepLabel
              error={error}
              slots={{ stepIcon: StepIcon }}
              optional={
                summary && (
                  <Typography
                    variant="body2"
                    color={error ? 'error' : 'text.secondary'}
                    title={summary}
                    sx={{
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      maxWidth: 220,
                      lineHeight: 1.3,
                    }}
                  >
                    {summary}
                  </Typography>
                )
              }
              sx={{
                '& .MuiStepLabel-label': {
                  typography: 'body1',
                  fontWeight: 500,
                  whiteSpace: 'nowrap',
                  lineHeight: 1.3,
                },
                '& .MuiStepLabel-label.Mui-active, & .MuiStepLabel-label.Mui-completed': {
                  fontWeight: 600,
                },
                '& .MuiStepLabel-iconContainer': { pr: 1.5 },
              }}
            >
              {i18n.t(STEP_LABELS[step])}
            </StepLabel>
          </Step>
        )
      })}
    </Stepper>
  )
}
