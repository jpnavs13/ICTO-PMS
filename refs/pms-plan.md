# ICTO-PMS — Finalized App Plan

## Overview
Android app for **Western Philippines University - ICTO** to digitize preventive maintenance. Offline-first, multi-device sync via Firebase, QR-based asset tracking, sticker printer support.

---

## Tech Stack

| Layer | Choice | Why |
|---|---|---|
| Framework | **React Native** (Expo dev build) | JavaScript, native module support |
| Database | **Firebase Firestore** (offline persistence) | Built-in offline + real-time sync across devices |
| Auth | **Firebase Auth** (email/PIN) | Multi-user, offline cached credentials after first login |
| State | **Zustand** | Lightweight, minimal boilerplate |
| QR Scan | **react-native-vision-camera** + ML Kit frame processor | Fast, reliable live scanning |
| Printer | **Abstraction layer** (BT ESC/POS + WiFi TCP + USB OTG) | Supports any available printer |
| PDF | **react-native-html-to-pdf** | Generate completed checklist as PDF matching paper form |
| Signature | **react-native-signature-canvas** | Digital sign-off on PM completion |
| Photos | **react-native-image-picker** + **Firebase Storage** | Attach photos to PM records, sync across devices |
| Notifications | **@notifee/react-native** | Local reminders for overdue/due-soon PMs |
| UI Kit | **React Native Paper** | Material Design 3 components |

---

## Database Schema (Firestore Collections)

### `users`
| Field | Type | Notes |
|---|---|---|
| uid | string | Firebase Auth UID |
| name | string | Full name |
| role | string | "admin" or "technician" |
| designation | string | e.g. "IT Officer I" |
| office | string | Default: "ICTO" |
| pin | string | Hashed PIN |
| created_at | timestamp | |
| created_by | string | Admin who created account |

### `assets`
| Field | Type | Notes |
|---|---|---|
| id | string | Auto-generated PMS Code, e.g. "ICTO-001" |
| qr_format | string | "legacy" (supply office QR) or "app" |
| **Legacy QR Fields** | | From supply office sticker |
| item_id | string | System-generated Item ID from supply office |
| model | string | e.g. "Latitude 3420" |
| brand | string | e.g. "Dell" |
| cpu | string | e.g. "Intel i5-1135G7" |
| issued_to | string | Personnel assigned |
| **App Fields** | | |
| article | string | From property tag, e.g. "LAPTOP" |
| property_no | string | Property number |
| equipment_type | string | Desktop, Laptop, Printer, etc. |
| office | string | College/Office |
| location | string | Building/Room |
| end_user | string | Current assigned user |
| serial_number | string | Unit serial number |
| unit_cost | number | Acquisition cost |
| date_acquired | timestamp | Date of acquisition |
| fund_source | string | e.g. "FUND 164" |
| date_registered | timestamp | |
| last_pm_date | timestamp | Most recent PM date |
| next_pm_due | timestamp | Estimated next PM due date |
| status | string | "ok", "overdue", "due_soon" |
| device_lock | map | `{ uid, name, locked_at }` — prevents concurrent edits; auto-releases after 1 hour |
| created_at | timestamp | |
| updated_at | timestamp | |

### `pm_records`
| Field | Type | Notes |
|---|---|---|
| id | string | Auto-generated |
| asset_id | string | FK → assets |
| pm_code | string | Auto-generated, e.g. "ICTO-001-20260720-01" |
| technician_id | string | FK → users |
| technician_name | string | Denormalized |
| designation | string | Technician's position |
| date | timestamp | Date of PM |
| status | string | "draft" (resumable) or "completed" (locked) |
| tasks | array | `[{ category, task, status: "ok"\|"repair"\|"na" }]` |
| findings | string | Recommendations / Findings |
| signature | string | Base64 PNG of technician's digital signature |
| photos | array | `[{ uri, caption, storage_url, uploaded: bool, timestamp }]` |
| created_at | timestamp | |
| updated_at | timestamp | |

### `audit_logs`
| Field | Type | Notes |
|---|---|---|
| id | string | Auto-generated |
| user_id | string | FK → users |
| user_name | string | Denormalized |
| action | string | "create", "update", "delete", "complete", "unlock", "print" |
| entity_type | string | "asset", "pm_record", "user" |
| entity_id | string | ID of affected record |
| changes | map | `{ field: { old, new } }` |
| timestamp | timestamp | |

---

## PMS Code Format
```
[Office Abbreviation]-[Sequential Number]

Examples:
  ICTO-001   (first asset in ICTO)
  ICTO-002   (second asset in ICTO)
  CAS-001    (first asset in CAS)
```

PM Record Code:
```
[PMS Code]-[Date YYYYMMDD]-[Sequence]

Example:
  ICTO-001-20260720-01
```

---

## Checklist Tasks (from official WPU form)

| Category | Tasks | Status Options |
|---|---|---|
| System Boot | With Power, With Display, Normal boot | Ok / Repair / N/A |
| Hardware | Graphics Card/Video Card, RAM, CPU, Storage (HDD/SSD), Laptop Battery, Fan/Cooling system | Ok / Repair / N/A |
| BIOS | Settings | Ok / Repair / N/A |
| Network | TCP/IP Configuration, Firewall settings, Update Network Driver (if needed) | Ok / Repair / N/A |
| Virus & Malware | System Scan (Quick/Full), Update Antivirus applications (if needed) | Ok / Repair / N/A |
| Software | Check software licenses, Software update (if needed) | Ok / Repair / N/A |
| Cleanup | Perform Disk Cleanup | Ok / Repair / N/A |
| Peripherals | UPS/AVR, Monitor (desktop/laptop), Mouse, Keyboard/Touchpad, Cables properly connected | Ok / Repair / N/A |
| Clean | Dust removed | Ok / Repair / N/A |

---

## QR Code Formats

### Legacy (Supply Office Property Tag)
Format unknown — parsed by flexible extractor on scan. Known fields from sticker:
- Article type (e.g. "LAPTOP")
- Inventory No. (e.g. "MAIN-2025-1040503000-00235")
- Serial Number
- Unit Cost
- Location
- Date Acquired
- Fund Source

The QR likely encodes the **Inventory No.** or a combination of fields. Parser will handle multiple formats (plain text, JSON, URL).

### App-Generated (New Tag)
```json
{"v":2,"id":"ICTO-001","office":"ICTO"}
```
Minimal payload — full data resolved from Firestore on scan.

---

## Device Lock & Collision Prevention

- When a technician taps "Start PM", the asset is locked to their UID
- Other devices see: *"🔒 Being inspected by Juan Dela Cruz since 10:30 AM"*
- Lock auto-releases after **1 hour** of inactivity
- Lock releases on: PM completion, cancellation, or admin force-unlock
- Implemented via Firestore document field with timestamp comparison

---

## Offline & Sync Architecture

```
       Device A ────────── Device B
          │                     │
     Firestore SDK          Firestore SDK
     (offline cache)        (offline cache)
          │                     │
          └────────┬────────────┘
                   │
            Firestore (Cloud)
                   |
           Firebase Storage (photos)
```

- **Offline:** All CRUD operations hit local cache immediately
- **Online:** Auto-syncs to Firestore → propagated to all devices
- **First login:** Requires internet (Firebase Auth). Subsequent logins work offline
- **New device:** Syncs all data from Firestore on first launch (requires internet)
- **Photos:** Stored locally while offline → queued for upload → synced via Firebase Storage URLs

---

## Printer Architecture

```
PrinterService.print(assetData)
         |
    +----+----+    +-----------+    +------------+
    | Bluetooth|    |   WiFi    |    |   USB OTG  |
    | ESC/POS  |    |  TCP/IP   |    |   Serial   |
    | discovery|    |  manual IP|    |  auto-detect|
    +----------+    +-----------+    +------------+
```

All three protocols produce a consistent tag output:
```
+------------------------------+
|         WPU - ICTO           |
|       PROPERTY TAG           |
|                              |
|   [QR CODE]    ICTO-001     |
|                Laptop        |
|                ICTO Office   |
|                              |
|   Last PM: 2026-07-20       |
|   Next PM: 2026-10-20       |
+------------------------------+
```

---

## App Screens (14)

| # | Screen | Description |
|---|---|---|
| 1 | **Login** | PIN entry; offline-capable after first Firebase Auth login |
| 2 | **Dashboard** | Total assets, overdue/due-soon counts, quick action buttons (Scan QR, Add Asset, View Inventory) |
| 3 | **QR Scanner** | Live camera with overlay; handles legacy supply office QR and app-generated QR |
| 4 | **Asset Form** | Add new or edit existing asset; pre-filled from scanned QR data |
| 5 | **Inventory** | Searchable, filterable list of all assets with status badges |
| 6 | **Asset Detail** | Full asset info card + complete PM history (newest first) |
| 7 | **PM Checklist** | Task toggles (Ok/Repair/N/A), findings text, photo attach, signature pad |
| 8 | **PM Record Detail** | Read-only view of completed PM; PDF export button |
| 9 | **Signature Pad** | Canvas for digital signature, clear/save/confirm |
| 10 | **PDF Viewer** | Display generated PDF, share via device share sheet |
| 11 | **Printer Setup** | Scan Bluetooth printers, enter WiFi IP, detect USB; test print; save preference |
| 12 | **Print Preview** | Preview tag layout before sending to printer |
| 13 | **User Management** | Admin: add/edit/remove technicians |
| 14 | **Settings** | Profile, change PIN, printer config, backup/export, about |

---

## Project Structure

```
ICTO-PMS/
├── App.js
├── app.json
├── firebase.js
├── src/
│   ├── components/
│   │   ├── TaskRow.js
│   │   ├── AssetCard.js
│   │   ├── StatusBadge.js
│   │   ├── PhotoAttachment.js
│   │   ├── SignaturePad.js
│   │   └── PrintPreview.js
│   ├── screens/
│   │   ├── Login.js
│   │   ├── Dashboard.js
│   │   ├── Scanner.js
│   │   ├── AssetForm.js
│   │   ├── Inventory.js
│   │   ├── AssetDetail.js
│   │   ├── PMChecklist.js
│   │   ├── PMRecordDetail.js
│   │   ├── PrinterSetup.js
│   │   ├── PrintPreview.js
│   │   ├── PDFViewer.js
│   │   ├── UserManagement.js
│   │   ├── Settings.js
│   │   └── BackupExport.js
│   ├── services/
│   │   ├── firebase.js
│   │   ├── firestore.js
│   │   ├── auth.js
│   │   ├── scanner.js
│   │   ├── printer.js
│   │   ├── pdf.js
│   │   ├── photos.js
│   │   └── notifications.js
│   ├── store/
│   │   ├── authStore.js
│   │   ├── assetStore.js
│   │   └── printerStore.js
│   ├── navigation/
│   │   ├── AuthStack.js
│   │   └── MainTabs.js
│   ├── utils/
│   │   ├── pmsCode.js
│   │   ├── dates.js
│   │   └── audit.js
│   └── assets/
│       ├── icons/
│       └── images/
└── package.json
```

---

## Implementation Phases

### Phase 1 — Foundation
- Initialize Expo project with dev build
- Set up Firebase project (Firestore, Auth, Storage)
- Implement PIN-based login (Firebase Auth email + PIN)
- Navigation skeleton (Auth stack, Main tabs)
- Firestore schema deployed

### Phase 2 — Assets & QR
- QR scanner with vision-camera + ML Kit
- Flexible QR parser (legacy + app format)
- Asset add/edit form (pre-fills from QR)
- Inventory list with search + filter
- Asset detail view

### Phase 3 — PM Workflow
- PM checklist form with all 17 tasks
- Draft save/resume (status: "draft")
- Task toggling (Ok/Repair/N/A with color coding)
- Findings text area
- Photo capture + attach (local + Firebase Storage sync)
- Signature capture (react-native-signature-canvas)
- PM completion (status: "completed", locks record)
- PM history list on asset detail

### Phase 4 — Printer
- Printer abstraction service (BT + WiFi + USB)
- Bluetooth scanner and pairing screen
- WiFi manual IP configuration
- USB OTG auto-detection
- Tag layout design + print preview
- Print functionality

### Phase 5 — PDF & Export
- Generate PDF from completed PM record (matching paper form layout)
- PDF viewer screen
- Share PDF via device share sheet
- CSV export (assets, PM records)
- JSON backup/restore

### Phase 6 — Dashboard, Notifications & Polish
- Dashboard with real-time stats (total, overdue, due-soon, completed)
- Local notifications for daily PM reminders
- Device lock timeout (1 hour auto-release)
- Audit trail viewer
- User management (admin: add/edit/remove)
- Settings screen
- Error handling, loading states, empty states

---

## Data Flow Examples

### Scanning a Legacy QR
```
User taps "Scan QR"
  → Camera opens
  → QR detected → legacy parser runs
  → Extracts: item_id, model, brand, cpu, issued_to
  → Lookup item_id in Firestore
    ├── Found → Open Asset Detail → "Start PM" button
    └── Not found → Pre-fill Asset Form → User completes fields
         → Save → Generate app QR
         → (Optionally) Print tag
```

### Completing a PM Inspection
```
User scans asset QR (legacy or app)
  → Asset Detail opens → Tap "Start PM"
  → Asset locked (device_lock set)
  → PM Checklist opens (pre-filled with today's date, technician)
  → User taps tasks to set Ok/Repair/N/A
  → Adds findings text
  → Attaches photos (camera or gallery)
  → Signs on signature pad → Confirm
  → Tap "Complete"
  → PM saved (status: "completed")
  → Asset unlocked (device_lock cleared)
  → last_pm_date updated, next_pm_due calculated
  → (Optionally) Print tag / Generate PDF
```
