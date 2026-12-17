import { Alert, Chip } from '@mui/material'
import { DataGrid } from '@mui/x-data-grid'
import type { GridColDef, GridPaginationModel } from '@mui/x-data-grid'
import { deDE, enUS } from '@mui/x-data-grid/locales'
import { useEffect, useMemo, useState } from 'react'
import { toErrorLike } from '../api/client.ts'
import type { Check, ValidationIssue } from '../api/types.ts'
import { useApi } from '../app/ApiContext.tsx'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'
import { columnLabel } from './issueColumn.ts'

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
export function IssuesGrid({ jobId, check }: { jobId: string; check: Check | null }) {
  const api = useApi()
  const { t, lang, messages, issueMessage, errorMessage } = useI18n()
  const [pagination, setPagination] = useState<GridPaginationModel>({ page: 0, pageSize: 25 })
  const [rows, setRows] = useState<IssueRow[]>([])
  const [rowCount, setRowCount] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<ErrorLike | null>(null)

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
        width: 120,
        renderCell: ({ row }) => (
          <Chip
            size="small"
            color={row.severity === 'ERROR' ? 'error' : 'warning'}
            label={messages.severities[row.severity]}
          />
        ),
      },
      { field: 'sheet', headerName: t('colSheet'), width: 150 },
      { field: 'row', headerName: t('colRow'), width: 80, type: 'number' },
      {
        field: 'column',
        headerName: t('colColumn'),
        width: 210,
        valueGetter: (_value, row) => columnLabel(row),
      },
      { field: 'value', headerName: t('colValue'), width: 180 },
      {
        field: 'message',
        headerName: t('colMessage'),
        flex: 1,
        minWidth: 280,
        valueGetter: (_value, row) => issueMessage(row),
      },
    ],
    [t, messages, issueMessage],
  )

  if (error) return <Alert severity="error">{errorMessage(error)}</Alert>

  return (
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
      getRowHeight={() => 'auto'}
      localeText={GRID_LOCALES[lang]}
      sx={{ bgcolor: 'background.paper', '& .MuiDataGrid-cell': { py: 1 } }}
      autoHeight
    />
  )
}
