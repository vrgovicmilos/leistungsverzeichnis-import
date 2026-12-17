import KeyboardArrowDownIcon from '@mui/icons-material/KeyboardArrowDown'
import KeyboardArrowUpIcon from '@mui/icons-material/KeyboardArrowUp'
import Inventory2OutlinedIcon from '@mui/icons-material/Inventory2Outlined'
import {
  Alert,
  Box,
  Chip,
  CircularProgress,
  Collapse,
  IconButton,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  Typography,
} from '@mui/material'
import { useEffect, useMemo, useState } from 'react'
import { toErrorLike } from '../api/client.ts'
import type { CatalogSnapshot } from '../api/types.ts'
import { useApi } from '../app/ApiContext.tsx'
import { DownloadCatalogButton } from '../app/DownloadCatalogButton.tsx'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'
import { groupCatalog } from './groupCatalog.ts'
import type { AreaTypeGroup } from './groupCatalog.ts'

const ROWS_PER_PAGE = 25
/** Chips shown per area type; the expanded row lists every category. */
const MAX_CHIPS = 5

/** The tenant's catalog, loaded each time the view is shown. */
export function CatalogView() {
  const api = useApi()
  const { t, errorMessage } = useI18n()
  const [catalog, setCatalog] = useState<CatalogSnapshot | null>(null)
  const [error, setError] = useState<ErrorLike | null>(null)
  const [page, setPage] = useState(0)

  useEffect(() => {
    let current = true
    api
      .getCatalog()
      .then((snapshot) => current && setCatalog(snapshot))
      .catch((e: unknown) => current && setError(toErrorLike(e)))
    return () => {
      current = false
    }
  }, [api])

  const groups = useMemo(() => (catalog ? groupCatalog(catalog) : []), [catalog])

  if (error) return <Alert severity="error">{errorMessage(error)}</Alert>
  if (!catalog) {
    return (
      <Stack
        direction="row"
        spacing={2}
        sx={{ py: 6, alignItems: 'center', justifyContent: 'center' }}
      >
        <CircularProgress size={24} />
        <Typography>{t('catalogLoading')}</Typography>
      </Stack>
    )
  }

  if (groups.length === 0) {
    return (
      <Paper sx={{ p: 6, textAlign: 'center' }}>
        <Stack spacing={2} sx={{ alignItems: 'center' }}>
          <Inventory2OutlinedIcon color="disabled" sx={{ fontSize: 56 }} />
          <Typography variant="h6">{t('catalogEmpty')}</Typography>
          <Typography color="text.secondary">{t('catalogEmptyHint')}</Typography>
          <DownloadCatalogButton label="downloadTemplate" variant="contained" />
        </Stack>
      </Paper>
    )
  }

  return (
    <Stack spacing={2}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'baseline' }}>
        <Typography variant="h6">{t('catalogTitle')}</Typography>
        <Typography variant="body2" color="text.secondary">
          {t('catalogCounts', {
            areaTypes: catalog.areaTypes.length,
            categories: catalog.categories.length,
            performanceTypes: catalog.performanceTypes.length,
          })}
        </Typography>
      </Stack>
      <TableContainer component={Paper}>
        <Table>
          <TableHead>
            <TableRow>
              <TableCell width={56} />
              <TableCell>{t('colAreaType')}</TableCell>
              <TableCell>{t('colCategories')}</TableCell>
              <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                {t('colPerformanceTypes')}
              </TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {groups.slice(page * ROWS_PER_PAGE, (page + 1) * ROWS_PER_PAGE).map((group) => (
              <AreaTypeRow key={group.name} group={group} />
            ))}
          </TableBody>
        </Table>
        {groups.length > ROWS_PER_PAGE && (
          <TablePagination
            component="div"
            count={groups.length}
            page={page}
            onPageChange={(_event, next) => setPage(next)}
            rowsPerPage={ROWS_PER_PAGE}
            rowsPerPageOptions={[ROWS_PER_PAGE]}
          />
        )}
      </TableContainer>
    </Stack>
  )
}

function AreaTypeRow({ group }: { group: AreaTypeGroup }) {
  const { t, messages } = useI18n()
  const [open, setOpen] = useState(false)
  return (
    <>
      <TableRow
        data-testid={`area-type-${group.name}`}
        sx={{ '& > td': { borderBottom: open ? 0 : undefined } }}
      >
        <TableCell>
          <IconButton
            size="small"
            aria-label={t('expandRow')}
            aria-expanded={open}
            onClick={() => setOpen(!open)}
          >
            {open ? <KeyboardArrowUpIcon /> : <KeyboardArrowDownIcon />}
          </IconButton>
        </TableCell>
        <TableCell>
          <Typography sx={{ fontWeight: 600 }}>{group.name}</Typography>
        </TableCell>
        <TableCell>
          {group.categories.length === 0 ? (
            <Typography variant="body2" color="text.secondary">
              {t('noCategories')}
            </Typography>
          ) : (
            <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
              {group.categories.slice(0, MAX_CHIPS).map((category) => (
                <Chip key={category.name} size="small" label={category.name} />
              ))}
              {group.categories.length > MAX_CHIPS && (
                <Chip
                  size="small"
                  variant="outlined"
                  label={t('chipsMore', { count: group.categories.length - MAX_CHIPS })}
                  onClick={() => setOpen(true)}
                />
              )}
            </Stack>
          )}
        </TableCell>
        <TableCell align="right">{group.performanceTypeCount}</TableCell>
      </TableRow>
      <TableRow>
        <TableCell colSpan={4} sx={{ py: 0 }}>
          <Collapse in={open} timeout="auto" unmountOnExit>
            <Stack spacing={2} sx={{ py: 2, pl: { md: 7 } }}>
              {group.categories.map((category) => (
                <Box key={category.name}>
                  <Typography variant="subtitle2" gutterBottom>
                    {category.name}
                    {category.code && (
                      <Chip size="small" variant="outlined" label={category.code} sx={{ ml: 1 }} />
                    )}
                  </Typography>
                  {category.performanceTypes.length === 0 ? (
                    <Typography variant="body2" color="text.secondary">
                      {t('noPerformanceTypes')}
                    </Typography>
                  ) : (
                    <Table size="small">
                      <TableHead>
                        <TableRow>
                          <TableCell>{t('colName')}</TableCell>
                          <TableCell>{t('colSchedule')}</TableCell>
                          <TableCell>{t('colActive')}</TableCell>
                          <TableCell align="right">{t('colDuration')}</TableCell>
                        </TableRow>
                      </TableHead>
                      <TableBody>
                        {category.performanceTypes.map((performanceType) => (
                          <TableRow key={performanceType.name}>
                            <TableCell>{performanceType.name}</TableCell>
                            <TableCell>
                              {performanceType.cleaningSchedule
                                ? messages.schedules[performanceType.cleaningSchedule]
                                : t('empty')}
                            </TableCell>
                            <TableCell>
                              {performanceType.active === null
                                ? t('empty')
                                : performanceType.active
                                  ? t('yes')
                                  : t('no')}
                            </TableCell>
                            <TableCell align="right">
                              {performanceType.estimatedDurationMinutes === null
                                ? t('empty')
                                : t('durationMinutes', {
                                    minutes: performanceType.estimatedDurationMinutes,
                                  })}
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </Box>
              ))}
            </Stack>
          </Collapse>
        </TableCell>
      </TableRow>
    </>
  )
}
