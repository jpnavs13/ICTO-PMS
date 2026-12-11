# ICTO-PMS Full Project Audit Report

**Audit Date:** 2026-12-11  
**App:** ICTO-PMS (`com.example.ictopms`)  
**Platform:** Android (Kotlin / Jetpack Compose / Firebase)  
**Scope:** All 41 Kotlin source files, Gradle/Android configuration, resources, Git tracking state, and feature parity against `refs/pms-plan.md` and the prior `refs/audit-results.md`.

---

## Executive Summary

| Severity | Count | Key Themes |
|---|---:|---|
| **Critical (Crashes, Data Loss, Auth/Security)** | 10 | Navigation crash on Start PM, edit wipes PM history, broken device lock field name, admin signed out on technician creation, plaintext PINs + open Firestore rules, scanner permanently closes on recomposition |
| **High (Broken Core Flows & Concurrency)** | 11 | Race condition on PM completion, broken LazyColumn category headers, missing session restore, photo upload unimplemented (cache-only), printer NPE/SecurityException, unvalidated print preview |
| **Medium (Logic Gaps, Stubs & UX)** | 12 | Signature still a dummy string, PDF/CSV/JSON/PIN-change/remove-user/test-print stubs, raw vs computed status mismatch, main-thread Excel parsing, unconfirmed delete, dead `AuditRepository` |
| **Low (Build, Hygiene & Tests)** | 8 | Missing `proguard-rules.pro`, oversized drawables (2 MB), `com.example` package ID, zero real unit/UI tests, inconsistent back icons, unused deps/dead methods |
| **Total** | **41** | |

---

## Phase Remediation Tracker

| Phase | Focus Area | Status | Target Findings | Test Verification |
|---|---|---|---|---|
| **Phase 1** | Critical Crashes, Data Loss & Scanner | **Done** | #1, #2, #3, #4, #8 | Passed (8/8 unit tests) |
| **Phase 2** | Security, Auth & Firebase Config | **Done** | #5, #6, #7, #10, #15, #18, #28 | Passed (12/12 unit tests) |
| **Phase 3** | PM Workflow, Atomic IDs & Sync | **Done** | #9, #11, #12, #13, #14, #21, #24, #25, #26, #27 | Passed (19/19 unit tests) |
| **Phase 4** | Feature Completion (Signature, Printer, QR, Excel, PDF, Backup) | **Done** | #16, #17, #19, #20, #22, #23 | Passed (31/31 unit tests) |
| **Phase 5** | UI/UX Polish, Build Hygiene & Final Build | **Done** | #29, Low #1–#8 | Passed (31/31 tests + `assembleDebug`) |

---

## Critical Findings (Crashes, Data Loss & Security)

- [x] **#1 (Phase 1) — Starting a PM Inspection Crashes Immediately (Empty Path Segment)** *(Fixed in `AppNavigation.kt`, `AppNavHost.kt`: switched `recordId` to optional query param `?recordId={recordId}` with `defaultValue = ""`)*

- [x] **#2 (Phase 1) — Editing an Asset Wipes Out PM History Dates, Status, Lock & Acquisition Date** *(Fixed in `AssetFormScreen.kt`: uses `base.copy(...)` to preserve metadata/PM fields and adds Date Acquired input)*

- [x] **#3 (Phase 1) — Asset Edit Form Displays Blank or Stale Data Because `remember` Has No Key** *(Fixed in `AssetFormScreen.kt`, `AppNavHost.kt`: keyed `remember(existingAsset)` and cleared/guarded `assetDetailState` on route entry)*

- [x] **#4 (Phase 1) — Device Locking Writes to Wrong Firestore Field (`deviceLock` vs `device_lock`)** *(Fixed in `Asset.kt`, `AssetRepository.kt`: updated to `"device_lock"`, added `DeviceLock.isExpired` / `Asset.isLockedByOther`, and made `lockDevice` transactional)*

- [x] **#5 (Phase 2) — Creating a Technician Logs Out the Admin & Overwrites PIN with Password** *(Fixed in `AuthRepository.kt`, `AuthViewModel.kt`, `UserManagementScreen.kt`: uses secondary `FirebaseApp` `"UserCreatorApp"` so admin stays signed in, unified masked PIN input with confirmation, and always resets `isLoading`)*

- [x] **#6 (Phase 2) — Plaintext PIN Storage, Static Password Derivation & Open Firestore Rules** *(Fixed in `User.kt`, `AuthRepository.kt`, `firestore.rules`, `storage.rules`, `README.md`: removed `pin` from `User` Firestore model, enforced role-based Firestore & Storage security rules — deploy via Firebase CLI)*

- [~] **#7 (Phase 2) — Sensitive Institutional Spreadsheets & Credentials Tracked in Git** *(Index fixed via `.gitignore` + `git rm --cached` on `refs/*.xlsx`/`pdf`/`jpg`/`docx` and `.artifacts/`; `[!] Manual Action Required`: scrub `commit 27777996` from Git history with `git filter-repo` and restrict the Firebase API key in Google Cloud Console)*

- [x] **#8 (Phase 1) — QR Scanner Permanently Breaks on Recomposition & Cutout Overlay Renders Solid Black** *(Fixed in `ScannerView.kt`, `ScannerScreen.kt`: `rememberUpdatedState`, scanner created/closed inside `DisposableEffect(lifecycleOwner)`, `CompositingStrategy.Offscreen` on overlay Canvas, and processing timeout guard)*

- [x] **#9 (Phase 3) — `saveAsset` ID Generation Breaks After #999, Corrupts on Non-Numeric IDs, and Is Racy** *(Fixed in `AssetRepository.kt`, `Asset.kt`: atomic Firestore transaction on `counters/{office}` generating `$OFFICE-###` IDs + batch allocator `saveAssetsBatch`)*

- [x] **#10 (Phase 2) — `AssetRepository` & `PMRepository` Queries Lack Composite Indexes (Silent Empty Lists)** *(Fixed in `firestore.indexes.json`: added composite indexes for `pm_records` and `assets`; deploy via `firebase deploy --only firestore:indexes`)*

---

## High-Severity Findings (Broken Core Flows & Concurrency)

- [x] **#11 (Phase 3) — Race Condition on PM Completion & Permanent Lock Leak on Back Navigation** *(Fixed in `PMViewModel.kt`, `AppNavHost.kt`: `completeChecklist` awaits save, PM date update, photo upload, unlock, and audit log before popping back; Back unlocks active draft)*

- [x] **#12 (Phase 3) — `LazyColumn` Category Headers Break on Scroll or Chip Click** *(Fixed in `PMChecklistScreen.kt`, `PMRecordDetailScreen.kt`: stateless index-based `tasks[index - 1].category != task.category` check inside `itemsIndexed`)*

- [x] **#13 (Phase 3) — `PMViewModel` State Bugs: Wipes `history`, Permanent `isSaving = true`, Duplicate `pmCode`** *(Fixed in `PMViewModel.kt`, `PMRepository.kt`: uses `.copy(...)` to preserve `history`, guards `record == null` before `isSaving = true`, computes daily `pmCode` sequence with full `pmsCode`)*

- [x] **#14 (Phase 3) — Photos Stored Only in Ephemeral `cacheDir` & Never Uploaded to Firebase Storage** *(Fixed in `CameraCaptureView.kt`, `PMRepository.kt`, `PMViewModel.kt`: writes to `filesDir/pm_photos`, manages camera binding in `DisposableEffect`, uploads pending photos to Firebase Storage)*

- [x] **#15 (Phase 2) — No Offline Session Restoration & Dynamic `startDestination` Conflict** *(Fixed in `AuthViewModel.kt`, `AppNavHost.kt`: added `restoreSession()` on init with `isInitializing` splash guard and static `Screen.Login.route` `startDestination`)*

- [x] **#16 (Phase 4) — `PrinterService` Crashes on Devices Without Bluetooth or Missing Android 12+ Permission** *(Fixed in `PrinterService.kt`, `PrinterSetupScreen.kt`: uses `BluetoothManager.adapter`, explicit `BLUETOOTH_CONNECT` check, valid 5-group `SPP_UUID`, and typed `PrintResult`)*

- [x] **#17 (Phase 4) — `PrintPreviewScreen` Ignores Its `assetId` Nav Argument & Risks `NullPointerException`** *(Fixed in `AppNavHost.kt`, `PrintPreviewScreen.kt`: loads `assetId` via `LaunchedEffect`, removes `!!`, generates QR bitmap asynchronously via `produceState`)*

- [x] **#18 (Phase 2) — Login Fallback Logic Double-Fails Network Errors & Can Lock Out Accounts** *(Fixed in `AuthRepository.kt`: catches only `FirebaseAuthInvalidCredentialsException` for raw-PIN migration fallback, isolates `updatePassword` errors, and removes Firestore `pin` comparison)*

- [x] **#19 (Phase 4) — Excel Import Runs on Main Thread, Corrupts Numeric Cells, and Leaks Workbook** *(Fixed in `ExcelImporter.kt`, `InventoryScreen.kt`, `AssetViewModel.kt`, `AssetRepository.kt`: `Dispatchers.IO`, `DataFormatter`, header column matching, `use {}` stream/workbook cleanup, `.xlsx`/`.xls` filter, and batched Firestore writes)*

- [x] **#20 (Phase 4) — `QRParser` Strips Office Prefix (Cross-Office Collision) & Doesn't Parse Legacy Stickers** *(Fixed in `QRParser.kt`, `AssetRepository.kt`, `PrintPreviewScreen.kt`: pure-Kotlin JSON parser with null missing-ID check, full `pmsCode` preservation, legacy key-value sticker parsing, and `item_id` lookup)*

- [x] **#21 (Phase 3) — Unconfirmed, Unrestricted Asset Deletion + Broken Lock UX** *(Fixed in `AssetDetailScreen.kt`, `AppNavHost.kt`: added admin-only Delete action with confirmation `AlertDialog`, lock expiry + owner check, and admin Force Unlock button)*

---

## Medium-Severity Findings (Logic Gaps, Incomplete Stubs & UX)

- [x] **#22 (Phase 4) — Signature Capture Still Saves a Dummy String** *(Fixed in `SignatureCodec.kt`, `SignaturePad.kt`, `PMChecklistScreen.kt`, `PMRecordDetailScreen.kt`: encodes drawn strokes to Base64 PNG and renders decoded signature bitmap)*

- [x] **#23 (Phase 4) — Unimplemented Core Features (Toast/Placeholder Stubs)** *(Fixed in `PdfGenerator.kt`, `PDFViewerScreen.kt`, `file_paths.xml`, `BackupManager.kt`, `BackupExportScreen.kt`, `PrinterService.kt`, `PrinterSetupScreen.kt`, `SettingsScreen.kt`, `AppNavHost.kt`: implemented PDF generation/rendering/FileProvider sharing, ESC/POS QR tag printing & live Test Connection, CSV/JSON export & JSON restore, Change PIN dialog, and Remove Technician. WorkManager overdue notifications remain optional/deferred)*

- [x] **#24 (Phase 3) — Status Badge Mismatch Between Dashboard and Inventory/Detail Screens** *(Fixed in `InventoryScreen.kt`, `AssetDetailScreen.kt`: switched to `asset.computedStatus`)*

- [x] **#25 (Phase 3) — `PMRecordDetailScreen` Broken String Interpolation & Missing Photo/Signature Rendering** *(Fixed in `PMRecordDetailScreen.kt`, `PMChecklistScreen.kt`: fixed `"Photos (${record.photos.size})"` and `"Photo ${i + 1}"`, added `AsyncImage` photo rendering; signature image rendering completed in Phase 4)*

- [x] **#26 (Phase 3) — `AuditRepository` Is Unused & Has Internal Bugs** *(Fixed in `AuditLog.kt`, `AuditRepository.kt`, `AssetViewModel.kt`, `PMViewModel.kt`: added `@PropertyName` annotations, `.await()`, and wired create/update/delete/unlock/complete audit logs)*

- [x] **#27 (Phase 3) — Silent Error Swallowing Across ViewModels & Repositories** *(Fixed in `AssetRepository.kt`, `PMRepository.kt`, `AssetViewModel.kt`, `PMViewModel.kt`: added `Result`-based error propagation, `Log.e`/`Log.w`, and resolved `saveAsset` loading race)*

- [x] **#28 (Phase 2) — Security & Permission Hygiene in `AndroidManifest.xml` & `AddTechnicianDialog`** *(Fixed in `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, `UserManagementScreen.kt`: `allowBackup="false"`, excluded all backup domains, removed `ACCESS_FINE_LOCATION`, scoped BT permissions with `maxSdkVersion="30"` and `neverForLocation`, masked PIN inputs)*

- [x] **#29 (Phase 5) — Missing Scroll Support & Input Hygiene on `LoginScreen` and `SettingsScreen`** *(Fixed in `LoginScreen.kt`, `SettingsScreen.kt`: added `verticalScroll` + `imePadding()`, email `.trim()`, updated copyright to `© 2026`)*

---

## Low-Severity Findings (Build, Performance, Maintainability & Testing)

- [x] **Low #1 (Phase 5) — Missing `proguard-rules.pro` & Minification Disabled** *(Added `app/proguard-rules.pro` with Firestore `@PropertyName` keep rules; release `isMinifyEnabled` left off until release signing is configured)*
- [ ] **Low #2 (Manual/External) — Placeholder `applicationId` (`com.example.ictopms`)** — Requires regenerating `google-services.json` in Firebase Console; left untouched in code.
- [x] **Low #3 (Phase 5) — Oversized Uncompressed Drawables (`app_icon.png`, `icto_logo.png`) & Manifest Icon Pointing to `@drawable/app_icon`** *(Updated `AndroidManifest.xml` to use `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`; source PNG compression optional)*
- [x] **Low #4 (Phases 1–5) — Zero Real Automated Tests** *(Added 6 unit test suites: `AssetModelTest`, `AuthValidationTest`, `PMLogicTest`, `QRParserTest`, `ExcelImporterTest`, `BackupAndUtilsTest` — 31/31 tests passing)*
- [x] **Low #5 (Phase 5) — Unsafe `Activity` Cast & Deprecated `statusBarColor` in `Theme.kt`** *(Fixed via `Context.findActivity()` tailrec unwrap and removed deprecated `statusBarColor`)*
- [x] **Low #6 (Phase 5) — Inconsistent `Text("<")` Back Icons & Deprecated `Divider` / `outlinedCardBorder().copy()`** *(Standardized `Icons.AutoMirrored.Filled.ArrowBack`, `HorizontalDivider`, `BorderStroke`, and `AutoMirrored` icons across all screens — 0 Kotlin compiler warnings)*
- [~] **Low #7 (Note) — Mutable `var` Data Classes for Firestore Serialization** *(Standard Firestore POJO requirement; mitigated via `.copy(...)` and keyed Compose state)*
- [x] **Low #8 (Phase 5) — Dead Code & Unused Dependencies** *(Removed unused `play-services-code-scanner` dependency and dead repository methods; wired `AuditRepository` and `FirebaseModule.storage`)*

---

## Remaining Manual / External Actions

1. **Deploy Firebase Rules & Indexes (#6, #10):** Run `firebase deploy --only firestore:rules,firestore:indexes,storage` against the `icto-pms` project.
2. **Scrub Sensitive Git History (#7):** Run `git filter-repo` (or BFG) to purge `refs/*.xlsx`, `refs/*.pdf`, `refs/supply sticker.jpg`, `refs/~$-Preventive Maintenance Checklist.docx`, and `app/google-services.json` from `commit 27777996`, then restrict the Firebase API key in Google Cloud Console by Android package name + SHA-1 fingerprint.
3. **Production `applicationId` Migration (Low #2):** Register a non-`com.example` package (e.g., `ph.edu.wpu.icto.pms`) in Firebase Console and replace `app/google-services.json` before Play Store / institutional release.
4. **Optional Enhancement (#23):** Add WorkManager periodic overdue/due-soon local notifications if background reminders are required.

---

## Prior Audit Resolution Tracker (vs. 2026-07-23 Report)

| Prior Item | Current Status | Notes |
|---|---|---|
| #1 `PMRecordDetailScreen` technician/date | **Fixed** | Data, photos, and Base64 signature bitmap all render |
| #2 Signature capture stub | **Fixed (Phase 4)** | `SignaturePad` + `SignatureCodec` encode/decode real Base64 PNG |
| #3 & #7 PIN/Firebase Auth security & desync | **Fixed (Phase 2)** | Plaintext `pin` removed from Firestore; secondary `FirebaseApp` user creation; Change PIN implemented |
| #4 `saveAsset` O(n) & racy ID gen | **Fixed (Phase 3)** | Transactional per-office `counters/{office}` allocator + `saveAssetsBatch` |
| #5 & #17 Draft save duplicates & `getDraftRecord` | **Fixed** | Resumes drafts and captures `savedId` |
| #6 Scanner `DisposableEffect` & debounce | **Fixed (Phase 1)** | `rememberUpdatedState`, lifecycle-scoped `barcodeScanner`, `Offscreen` overlay |
| #8 `AuditRepository` missing `id` | **Fixed (Phase 3)** | Added `.await()`, `@PropertyName` annotations, and wired actions |
| #9 Asset `overdue`/`due_soon` status | **Fixed (Phase 3)** | `computedStatus` used across Dashboard, Inventory, and AssetDetail |
| #10 `calculateNextPmDate` | **Fixed** | Adds 3 months to `baseDate` (`record.date`) |
| #11 Memory-only Firestore cache | **Fixed** | Uses `PersistentCacheSettings` |
| #12 Stub callbacks in `AppNavHost` | **Fixed (Phase 4)** | Wired PDF viewer/share, CSV/JSON export & JSON restore, Change PIN, Remove Tech |
| #13 Printer setup logic | **Fixed (Phase 4)** | `BluetoothManager`, `BLUETOOTH_CONNECT` check, valid `SPP_UUID`, QR ESC/POS commands, live Test Connection |
| #14 Composite Firestore indexes | **Fixed (Phase 2)** | Added `firestore.indexes.json` (needs CLI deploy) |
| #20 `PrintPreviewScreen` PM dates | **Fixed** | Formats dates and encodes full `pmsCode` QR asynchronously |
| #26 Hardcoded admin email | **Fixed** | Removed from `LoginScreen.kt` |

---

## Verification Log

- **Phase 1 (`.\gradlew.bat :app:testDebugUnitTest --no-daemon`):** `BUILD SUCCESSFUL` (exit code 0). Verified `AssetModelTest` (7 tests) + `ExampleUnitTest` (1 test) = 8/8 passing.
- **Phase 2 (`.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon`):** `BUILD SUCCESSFUL` (exit code 0). Verified `AssetModelTest` (7) + `AuthValidationTest` (4) + `ExampleUnitTest` (1) = 12/12 passing.
- **Phase 3 (`.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon`):** `BUILD SUCCESSFUL` (exit code 0). Verified `AssetModelTest` (7) + `AuthValidationTest` (4) + `PMLogicTest` (7) + `ExampleUnitTest` (1) = 19/19 passing.
- **Phase 4 (`.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon`):** `BUILD SUCCESSFUL` (exit code 0). Verified `AssetModelTest` (7) + `AuthValidationTest` (4) + `PMLogicTest` (7) + `QRParserTest` (5) + `ExcelImporterTest` (2) + `BackupAndUtilsTest` (5) + `ExampleUnitTest` (1) = 31/31 passing. (Also caught & fixed invalid 6-group `SPP_UUID` in `PrinterService.kt`.)
- **Phase 5 (`.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline --no-daemon`):** `BUILD SUCCESSFUL` (exit code 0, 0 Kotlin compiler warnings). All 31/31 unit tests passing and `app/build/outputs/apk/debug/app-debug.apk` built cleanly (132,814,084 bytes).
