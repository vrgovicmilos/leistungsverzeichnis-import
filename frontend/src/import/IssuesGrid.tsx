import ContentCopyIcon from '@mui/icons-material/ContentCopy'
import { Alert, Chip, IconButton, Snackbar, Stack, Tooltip } from '@mui/material'
import { DataGrid } from '@mui/x-data-grid'
import type { GridColDef, GridPaginationModel } from '@mui/x-data-grid'
import { deDE, enUS } from '@mui/x-data-grid/locales'
import { useEffect, useMemo, useState } from 'react'
import { toErrorLike } from '../api/client.ts'
import type { Check, ValidationIssue } from '../api/types.ts'
import { useApi } from '../app/ApiContext.tsx'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'
import { cellAddress, columnLabel } from './issueColumn.ts'

interface IssueRow extends ValidationIssue {
  id: number
}

const GRID_LOCALES = {
  de: deDE.components.MuiDataGrid.defaultProps.localeText,
  en: enUS.components.MuiDataGrid.defaultProps.localeText,
}

/**
 * The job's issues, paged by the server. The filter comes from the selected summary card; the
 * grid's own filtering and sorting are off because the API sorts in validation order.
 */
export function IssuesGrid({
  jobId,
  check,
  onOpenIssue,
}: {
  jobId: string
  check: Check | null
  onOpenIssue(issue: ValidationIssue): void
}) {
  const api = useApi()
  const { t, lang, messages, issueMessage, errorMessage } = useI18n()
  const [pagination, setPagination] = useState<GridPaginationModel>({ page: 0, pageSize: 25 })
  const [rows, setRows] = useState<IssueRow[]>([])
  const [rowCount, setRowCount] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<ErrorLike | null>(null)
  const [copied, setCopied] = useState<string | null>(null)

  useEffect(() => {
    let current = true
    api
      .getIssues(jobId, {
        check: check ?? undefined,
        page: pagination.page,
        size: pagination.pageSize,
      })
      .then((page) => {
        if (!current) return
        setRows(page.items.map((issue, i) => ({ ...issue, id: page.page * page.size + i })))
        setRowCount(page.totalItems)
        setError(null)
      })
      .catch((e: unknown) => current && setError(toErrorLike(e)))
      .finally(() => current && setLoading(false))
    return () => {
      current = false
    }
  }, [api, jobId, check, pagination.page, pagination.pageSize])

  const columns = useMemo<GridColDef<IssueRow>[]>(
    () => [
      {
        field: 'severity',
        headerName: t('colSeverity'),
        width: 110,
        renderCell: ({ row }) => (
          <Chip
            size="small"
            color={row.severity === 'ERROR' ? 'error' : 'warning'}
            label={messages.severities[row.severity]}
          />
        ),
      },
      {
        field: 'address',
        headerName: t('colAddress'),
        width: 240,
        valueGetter: (_value, row) => cellAddress(row),
        renderCell: ({ row }) => {
          const address = cellAddress(row)
          if (!address) return null
          return (
            <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
              <span style={{ fontFamily: 'monospace', whiteSpace: 'nowrap' }}>{address}</span>
              <Tooltip title={t('copyAddress', { address })}>
                <IconButton
                  size="small"
                  aria-label={t('copyAddress', { address })}
                  onClick={(event) => {
                    // Copying must not also open the preview of the row.
                    event.stopPropagation()
                    navigator.clipboard.writeText(address).then(
                      () => setCopied(address),
                      () => {},
                    )
                  }}
                >
                  <ContentCopyIcon sx={{ fontSize: 16 }} />
                </IconButton>
              </Tooltip>
            </Stack>
          )
        },
      },
      {
        field: 'column',
        headerName: t('colColumn'),
        width: 210,
        valueGetter: (_value, row) => columnLabel(row),
      },
      { field: 'value', headerName: t('colValue'), width: 130 },
      {
        field: 'message',
        headerName: t('colMessage'),
        flex: 1,
        minWidth: 240,
        valueGetter: (_value, row) => issueMessage(row),
      },
    ],
    [t, messages, issueMessage],
  )

  if (error) return <Alert severity="error">{errorMessage(error)}</Alert>

  return (
    <>
      <DataGrid
        rows={rows}
        columns={columns}
        rowCount={rowCount}
        loading={loading}
        paginationMode="server"
        paginationModel={pagination}
        onPaginationModelChange={(model) => {
          setLoading(true)
          setPagination(model)
        }}
        pageSizeOptions={[25, 50, 100]}
        disableColumnFilter
        disableColumnSorting
        disableColumnMenu
        disableRowSelectionOnClick
        onRowClick={({ row }) => row.sheet && onOpenIssue(row)}
        getRowHeight={() => 'auto'}
        localeText={GRID_LOCALES[lang]}
        sx={(theme) => ({
          bgcolor: 'background.paper',
          // The grid grows with the page, so its column header sticks below the page header
          // instead of scrolling away. Narrow screens keep the grid's own horizontal scroll.
          [theme.breakpoints.up('md')]: {
            '&, & .MuiDataGrid-main, & .MuiDataGrid-mainContent': { overflow: 'visible' },
            // The grid sets the scroller's overflow inline, so only !important overrides it.
            '& .MuiDataGrid-virtualScroller': { overflow: 'visible !important' },
            '& .MuiDataGrid-topContainer': {
              position: 'sticky',
              top: 'var(--app-header-height, 0px)',
              zIndex: 3,
            },
          },
          // Sheet and row live in the address; long messages and field names wrap instead of
          // being cut off.
          '& .MuiDataGrid-cell': { py: 1, whiteSpace: 'normal', wordBreak: 'break-word' },
          '& .MuiDataGrid-row': { cursor: 'pointer' },
        })}
        autoHeight
      />
      <Snackbar
        open={copied !== null}
        autoHideDuration={2500}
        onClose={() => setCopied(null)}
        message={copied && t('copied', { address: copied })}
      />
    </>
  )
}
