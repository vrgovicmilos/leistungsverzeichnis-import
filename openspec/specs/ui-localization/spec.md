# ui-localization Specification

## Purpose

Shows every text of the import UI, every validation issue and every API error in German or English, built from the stable codes and params the backend returns.

## Requirements

### Requirement: Every backend code has a German and an English message
The UI SHALL have a non-empty German and English message for every issue code and every error code the backend defines, and for the UI's own client-side codes (file not `.xlsx`, file too large, network error). A code missing in either language SHALL fail the build.

#### Scenario: All known codes are translated
- **WHEN** the issue codes of `IssueCode.java` and the error codes of `ErrorCode.java` are compared with the UI's code lists, and each code is looked up in German and in English
- **THEN** both lists equal the backend's, and every lookup returns a non-empty message that differs from the code itself

### Requirement: Params are interpolated into messages
A message SHALL insert the issue's or error's params by name; list params SHALL be joined with ", ". A param the message names but the payload lacks SHALL stay visible as its placeholder rather than disappear.

#### Scenario: Params fill the placeholders
- **WHEN** `SCHEDULE_INVALID` with params `{"allowed":["DAILY","WEEKLY","BIWEEKLY","MONTHLY"]}` and `NAME_DUPLICATE` with `{"firstRow":2}` are formatted in English and German
- **THEN** the messages contain `DAILY, WEEKLY, BIWEEKLY, MONTHLY` and `2` respectively, and no `{` remains

### Requirement: Unknown codes fall back to the backend's text
An error whose code the UI does not know SHALL be shown with the problem's English `detail`, or `title` when `detail` is missing; an issue with an unknown code SHALL be shown with its code.

#### Scenario: Unknown error code
- **WHEN** an error with code `SOMETHING_NEW` and detail `Something new went wrong` is formatted in German
- **THEN** the message is `Something new went wrong`

### Requirement: Language choice
The UI SHALL start in German when the browser's preferred language is German and in English otherwise, unless a language was chosen before. Choosing DE or EN in the app bar SHALL switch every text at once and SHALL be remembered across reloads in this browser.

#### Scenario: Chosen language is remembered
- **GIVEN** a browser whose preferred language is English
- **WHEN** the user chooses DE and the app is loaded again
- **THEN** the app bar and the upload step are shown in German
