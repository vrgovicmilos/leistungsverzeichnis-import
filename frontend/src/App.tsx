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
  useScrollTrigger,
} from '@mui/material'
import { useEffect, useMemo, useRef, useState } from 'react'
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
  const [stepperSlot, setStepperSlot] = useState<HTMLElement | null>(null)
  const scrolled = useScrollTrigger({ disableHysteresis: true, threshold: 0 })
  const header = useRef<HTMLDivElement>(null)

  // Scrolled-to and focused elements must stop below the sticky header, not under it.
  useEffect(() => {
    const element = header.current
    if (!element) return
    const root = document.documentElement
    const observer = new ResizeObserver(() => {
      root.style.setProperty('--app-header-height', `${element.offsetHeight}px`)
      root.style.scrollPaddingTop = `${element.offsetHeight + 8}px`
    })
    observer.observe(element)
    return () => observer.disconnect()
  }, [])

  return (
    <ApiContext.Provider value={api}>
      {/* App bar, tabs and the import stepper stay on top as one block. */}
      <Box
        ref={header}
        sx={(theme) => ({
          position: 'sticky',
          top: 0,
          zIndex: theme.zIndex.appBar,
          bgcolor: 'background.default',
          boxShadow: scrolled ? '0 2px 8px rgba(16, 24, 40, 0.10)' : 'none',
          transition: theme.transitions.create('box-shadow'),
        })}
      >
        <AppBar position="static">
          <Toolbar variant="dense" sx={{ gap: 2, minHeight: 56 }}>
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
        <Container maxWidth="lg">
          <Tabs value={area} onChange={(_event, next: Area) => setArea(next)}>
            <Tab value="import" label={t('areaImport')} />
            <Tab value="catalog" label={t('areaCatalog')} />
          </Tabs>
          <Box ref={setStepperSlot} hidden={area !== 'import'} />
        </Container>
      </Box>

      <Container maxWidth="lg" sx={{ py: 3 }}>
        {/* The flow stays mounted while the catalog is shown; a new tenant starts it again. */}
        <Box hidden={area !== 'import'}>
          <ImportFlow
            key={tenant}
            stepperSlot={stepperSlot}
            onOpenCatalog={() => setArea('catalog')}
          />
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
