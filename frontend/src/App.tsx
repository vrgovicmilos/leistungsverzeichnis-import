import {
  AppBar,
  Box,
  Container,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  Stack,
  Tab,
  Tabs,
  ToggleButton,
  ToggleButtonGroup,
  Toolbar,
  Typography,
} from '@mui/material'
import { useMemo, useState } from 'react'
import { createApi } from './api/client.ts'
import { TENANTS } from './api/types.ts'
import type { TenantId } from './api/types.ts'
import { ApiContext } from './app/ApiContext.tsx'
import { CatalogView } from './catalog/CatalogView.tsx'
import { useI18n } from './i18n/context.ts'
import { LANGUAGES } from './i18n/messages.ts'
import type { Language } from './i18n/messages.ts'
import { ImportFlow } from './import/ImportFlow.tsx'

type Area = 'import' | 'catalog'

export default function App() {
  const { t, lang, setLang } = useI18n()
  const [tenant, setTenant] = useState<TenantId>(1)
  const [area, setArea] = useState<Area>('import')
  const api = useMemo(() => createApi(tenant), [tenant])

  return (
    <ApiContext.Provider value={api}>
      <AppBar position="sticky">
        <Toolbar sx={{ gap: 2 }}>
          <Typography variant="h6" component="h1" sx={{ flexGrow: 1 }}>
            {t('appTitle')}
          </Typography>
          <FormControl size="small" sx={{ minWidth: 140 }}>
            <InputLabel id="tenant-label">{t('tenant')}</InputLabel>
            <Select
              labelId="tenant-label"
              label={t('tenant')}
              value={tenant}
              onChange={(event) => setTenant(Number(event.target.value) as TenantId)}
            >
              {TENANTS.map((id) => (
                <MenuItem key={id} value={id}>
                  {t('tenantOption', { id })}
                </MenuItem>
              ))}
            </Select>
          </FormControl>
          <ToggleButtonGroup
            size="small"
            exclusive
            value={lang}
            aria-label={t('language')}
            onChange={(_event, next: Language | null) => next && setLang(next)}
          >
            {LANGUAGES.map((language) => (
              <ToggleButton key={language} value={language} sx={{ px: 1.5 }}>
                {language.toUpperCase()}
              </ToggleButton>
            ))}
          </ToggleButtonGroup>
        </Toolbar>
      </AppBar>

      <Container maxWidth="lg" sx={{ py: 3 }}>
        <Tabs value={area} onChange={(_event, next: Area) => setArea(next)} sx={{ mb: 3 }}>
          <Tab value="import" label={t('areaImport')} />
          <Tab value="catalog" label={t('areaCatalog')} />
        </Tabs>
        {/* The flow stays mounted while the catalog is shown; a new tenant starts it again. */}
        <Box hidden={area !== 'import'}>
          <ImportFlow key={tenant} onOpenCatalog={() => setArea('catalog')} />
        </Box>
        {area === 'catalog' && (
          <Stack>
            <CatalogView key={tenant} />
          </Stack>
        )}
      </Container>
    </ApiContext.Provider>
  )
}
