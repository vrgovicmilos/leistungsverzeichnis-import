# Spec Delta

## MODIFIED Requirements

### Requirement: Formulas are rejected
Every cell SHALL hold a plain value. A formula cell SHALL produce the ERROR `FORMULA_NOT_ALLOWED` with check FORMAT, value the formula as Excel's formula bar shows it (`=` followed by the formula text) and `params.formula` the formula text; the field is treated as invalid.

#### Scenario: Formula cell is rejected
- **GIVEN** a `Categories` row whose `sort_order` is the formula `=1+2`
- **WHEN** it is validated
- **THEN** the issue is `FORMULA_NOT_ALLOWED` with value `=1+2` and `params.formula` `1+2`
