# DEIHS MMS Code Explanation Guide (For Defense)

Purpose: explain each code part so members know what it does, its function, and its role in the system.

## System Overview
- **Frontend/UI:** JavaFX controllers + FXML views (desktop).
- **Backend logic:** Service classes (validation, workflow, security, portal).
- **Data access:** DAO classes (SQL queries).
- **Database:** MySQL/MariaDB (`database/deihs_mms.sql`, db.properties).
- **Embedded web portal:** `LanWebServerService` serves LAN pages for QR scan/login/request submission.

## Config
Role: Loads settings from properties/env for DB and app behavior.

### `config/AppConfig.java`
- **What it is:** AppConfig
- **Main function/role:** Reads db.properties from the classpath, then applies an optional db.local.properties (working directory, then ~/.deihs-mms/), then any

## Database
Role: Database connection/pool and schema upgrade support.

### `db/Database.java`
- **What it is:** Database
- **Main function/role:** Single HikariCP pool shared by the whole application.
- **Key parts:** provides DB connections (pool/config) to all DAOs.

### `db/SchemaUpgrade.java`
- **What it is:** SchemaUpgrade
- **Main function/role:** Applies small, idempotent schema additions that were introduced after the original install script. Every change is guarded by an information_schema

## Models (Data Structures)
Role: Models carry data between UI, services, and DAOs (request records, users, attachments, etc.).

### `model/AccountRequest.java`
- **What it is:** AccountRequest
- **Main function/role:** A pending/processed self-registration request awaiting admin review.

### `model/AttachmentDraft.java`
- **What it is:** AttachmentDraft
- **Main function/role:** A file that travels with a request. The path is stored so the detail screen can open it again later.

### `model/AttachmentEntry.java`
- **What it is:** AttachmentEntry
- **Main function/role:** A photo or file attached to a request. The path is absolute on the PC that uploaded it, which is why the client shows the file name rather than

### `model/AuditLogEntry.java`
- **What it is:** AuditLogEntry
- **Main function/role:** Data record/model representing audit log entry used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/ChecklistTemplate.java`
- **What it is:** ChecklistTemplate
- **Main function/role:** Data record/model representing checklist template used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/Choice.java`
- **What it is:** Choice
- **Main function/role:** A combo box entry backed by an enum value. The label is what the user reads; the value is what gets stored. A null value means "no filter".

### `model/CommentEntry.java`
- **What it is:** CommentEntry
- **Main function/role:** A message on a request. Anyone who can see the request can post one.

### `model/CreatedRequest.java`
- **What it is:** CreatedRequest
- **Main function/role:** The result of filing a new request: the database id and the ticket number the requester will quote when following up.

### `model/DashboardData.java`
- **What it is:** DashboardData
- **Main function/role:** Everything the dashboard needs, in one snapshot.

### `model/Equipment.java`
- **What it is:** Equipment
- **Main function/role:** One row of the equipment inventory. facilityName is denormalized for the list.

### `model/EquipmentDraft.java`
- **What it is:** EquipmentDraft
- **Main function/role:** Values from the equipment form. facilityId is null when not installed/linked.

### `model/Facility.java`
- **What it is:** Facility
- **Main function/role:** One row of the facility registry. The two counters are computed by the DAO so the list can show how busy a facility is without extra round trips.

### `model/FacilityDraft.java`
- **What it is:** FacilityDraft
- **Main function/role:** The values typed into the facility form. Validation lives in {@code FacilityService}; this is only a carrier.

### `model/HistoryEntry.java`
- **What it is:** HistoryEntry
- **Main function/role:** One step in a request's status history.

### `model/LookupOption.java`
- **What it is:** LookupOption
- **Main function/role:** A selectable reference row (category, facility, equipment) for combo boxes. The label is what the user reads; the id is what is saved.

### `model/Notification.java`
- **What it is:** Notification
- **Main function/role:** One entry in a user's notification inbox.

### `model/Part.java`
- **What it is:** Part
- **Main function/role:** One row of the parts inventory. {@code lowStock} is derived by the DAO so the table can highlight items that need reordering without extra queries.

### `model/PartDraft.java`
- **What it is:** PartDraft
- **Main function/role:** The values typed into the part form. Validation lives in {@code PartService}; this is only a carrier.

### `model/PartReceiving.java`
- **What it is:** PartReceiving
- **Main function/role:** Data record/model representing part receiving used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/RegistrationDraft.java`
- **What it is:** RegistrationDraft
- **Main function/role:** Values submitted from the public registration form. Password arrives in plain text and is hashed by {@code RegistrationService} before storage.

### `model/ReportSummary.java`
- **What it is:** ReportSummary
- **Main function/role:** Data record/model representing report summary used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/RequestChecklist.java`
- **What it is:** RequestChecklist
- **Main function/role:** Data record/model representing request checklist used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/RequestChecklistItem.java`
- **What it is:** RequestChecklistItem
- **Main function/role:** Data record/model representing request checklist item used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/RequestDetail.java`
- **What it is:** RequestDetail
- **Main function/role:** Everything the detail screen shows about one request. Nullable ids and names are kept as wrappers so the UI can tell "unset" from "zero".

### `model/RequestDraft.java`
- **What it is:** RequestDraft
- **Main function/role:** What the New Request form collects, before validation and persistence.

### `model/RequestPart.java`
- **What it is:** RequestPart
- **Main function/role:** A part consumed by a maintenance request, joined with the part's display fields. The unit cost is snapshotted when the part is used so later price

### `model/RequestRow.java`
- **What it is:** RequestRow
- **Main function/role:** One row in a request table. Deliberately flat so it can be shown without extra lookups.

### `model/Role.java`
- **What it is:** Role
- **Main function/role:** The four system roles. The code matches roles.role_code in the database.

### `model/Schedule.java`
- **What it is:** Schedule
- **Main function/role:** A preventive maintenance schedule row with denormalized display names.

### `model/ScheduleDraft.java`
- **What it is:** ScheduleDraft
- **Main function/role:** Data record/model representing schedule draft used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/SlaPolicy.java`
- **What it is:** SlaPolicy
- **Main function/role:** Data record/model representing sla policy used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `model/User.java`
- **What it is:** User
- **Main function/role:** Authenticated user. Never carries the password hash.

### `model/UserCredentials.java`
- **What it is:** UserCredentials
- **Main function/role:** Internal credential bundle. Only the authentication layer should ever see the hash.

### `model/UserDraft.java`
- **What it is:** UserDraft
- **Main function/role:** Admin-entered user fields for create/edit. Password is only used on create.

### `model/WorkLog.java`
- **What it is:** WorkLog
- **Main function/role:** One dated entry in a request's work log: what was done, how long the asset was down, and when the work started and finished. Work logs feed the

### `model/WorkloadSummary.java`
- **What it is:** WorkloadSummary
- **Main function/role:** Data record/model representing workload summary used across UI/services/DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

## DAOs (Database Access)
Role: DAOs run SQL queries (SELECT/INSERT/UPDATE). They talk to MySQL through `Database.getConnection()`.

### `dao/AccountRequestDao.java`
- **What it is:** AccountRequestDao
- **Main function/role:** Persistence for self-registration requests. Approval creates a real user in a separate flow (service/Users module); this DAO only tracks the request.

### `dao/AppSettingsDao.java`
- **What it is:** AppSettingsDao
- **Main function/role:** DAO (Data Access Object) for app settings data; runs SQL queries via Database. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/AuditDao.java`
- **What it is:** AuditDao
- **Main function/role:** Database access for audit log insert/query. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/ChecklistDao.java`
- **What it is:** ChecklistDao
- **Main function/role:** DAO (Data Access Object) for checklist data; runs SQL queries via Database. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/DashboardDao.java`
- **What it is:** DashboardDao
- **Main function/role:** Read-only aggregate queries for the dashboard.

### `dao/EquipmentDao.java`
- **What it is:** EquipmentDao
- **Main function/role:** Equipment inventory queries with joined facility name for display.

### `dao/FacilityDao.java`
- **What it is:** FacilityDao
- **Main function/role:** Facility registry queries. Counters are computed with correlated subqueries so the list needs a single round trip per refresh.

### `dao/LookupDao.java`
- **What it is:** LookupDao
- **Main function/role:** Reference lists for combo boxes: categories, facilities, and equipment. All queries are read-only and return active records only.

### `dao/MaintenanceRecordDao.java`
- **What it is:** MaintenanceRecordDao
- **Main function/role:** DAO (Data Access Object) for maintenance record data; runs SQL queries via Database. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/NotificationDao.java`
- **What it is:** NotificationDao
- **Main function/role:** Reads and writes the in-app notification inbox.

### `dao/PartDao.java`
- **What it is:** PartDao
- **Main function/role:** Parts inventory and request consumption queries.

### `dao/PartReceivingDao.java`
- **What it is:** PartReceivingDao
- **Main function/role:** DAO (Data Access Object) for part receiving data; runs SQL queries via Database. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/ReportDao.java`
- **What it is:** ReportDao
- **Main function/role:** Aggregated maintenance reporting queries over a date range (reported_at).

### `dao/RequestDao.java`
- **What it is:** RequestDao
- **Main function/role:** Request queries. The list can be narrowed by keyword, status, priority, and by owner (assigned personnel or the staff member who reported it).

### `dao/RequestDetailDao.java`
- **What it is:** RequestDetailDao
- **Main function/role:** Reads and writes everything behind one request's detail screen.
- **Key parts:** loads request detail, history, comments, attachments for detail screen/portal.

### `dao/ScheduleDao.java`
- **What it is:** ScheduleDao
- **Main function/role:** Preventive maintenance schedule queries.

### `dao/SlaPolicyDao.java`
- **What it is:** SlaPolicyDao
- **Main function/role:** DAO (Data Access Object) for sla policy data; runs SQL queries via Database. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/UserDao.java`
- **What it is:** UserDao
- **Main function/role:** Database access for users (lookup, auth fields, 2FA fields, profile/account updates). Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `dao/WorkloadDao.java`
- **What it is:** WorkloadDao
- **Main function/role:** DAO (Data Access Object) for workload data; runs SQL queries via Database. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

## Services (Business Logic)
Role: Services contain business rules. They decide what is allowed (validation, permissions, workflow) before saving to DB.

### `service/AuthException.java`
- **What it is:** AuthException
- **Main function/role:** Raised for user-facing authentication problems. The message is safe to show in the UI.

### `service/AuthService.java`
- **What it is:** AuthService
- **Main function/role:** Authentication is the only place a password is ever compared. The role is read from the database — never chosen by the user at login.
- **Key parts:** BCrypt password check, DB lockout (`failed_attempts`/`locked_until`), 2FA verification/recovery code use.

### `service/BackupService.java`
- **What it is:** BackupService
- **Main function/role:** One-click database backup and restore for administrators.

### `service/ChecklistService.java`
- **What it is:** ChecklistService
- **Main function/role:** Service class for checklist business logic; validates input and coordinates DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `service/DigestService.java`
- **What it is:** DigestService
- **Main function/role:** Sends a scheduled email digest of maintenance request stats. Configuration is stored in app_settings; last-sent guard prevents duplicates.

### `service/EquipmentService.java`
- **What it is:** EquipmentService
- **Main function/role:** Service class for equipment business logic; validates input and coordinates DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `service/FacilityService.java`
- **What it is:** FacilityService
- **Main function/role:** Rules for the facility registry. The controller collects the form; this class normalises it, checks permissions and uniqueness, and writes the

### `service/GoogleOAuthService.java`
- **What it is:** GoogleOAuthService
- **Main function/role:** Desktop Google OAuth 2.0 (loopback redirect + system browser + PKCE). Config keys: google.clientId, google.clientSecret, google.redirectPort.

### `service/LanWebServerService.java`
- **What it is:** LanWebServerService
- **Main function/role:** Small embedded LAN web server so a QR scan opens a DEIHS MMS login/landing page. This is intentionally lightweight (JDK HttpServer, no extra dependencies).
- **Key parts:** `/login` (auth + 2FA + lockout), `/scan` (QR redirect), `/requests/new` (multipart upload), `/requests/view` (details/timeline/photos), `/attachments/file` (secure photo view).

### `service/NotificationService.java`
- **What it is:** NotificationService
- **Main function/role:** Writes notifications to the inbox and, when SMTP is configured, mirrors the important ones to email.

### `service/PartService.java`
- **What it is:** PartService
- **Main function/role:** Rules for the parts inventory and for recording parts used on a request. Stock changes are transactional in {@link PartDao}; this class adds

### `service/Permissions.java`
- **What it is:** Permissions
- **Main function/role:** Single source of truth for role permissions. Controllers hide what a role cannot use; services must re-check before writing.

### `service/ProfileService.java`
- **What it is:** ProfileService
- **Main function/role:** Self-service profile changes. Unlike {@link UserService}, every method here acts on the signed-in user and never accepts a role or an account id from

### `service/RegistrationService.java`
- **What it is:** RegistrationService
- **Main function/role:** Handles self-registration submissions. Accounts are created as pending requests for administrator review; no user row is inserted here.

### `service/RequestDetailService.java`
- **What it is:** RequestDetailService
- **Main function/role:** Business rules around one maintenance request: who may see it, who may assign it, and which status moves are legal for the signed-in role.

### `service/RequestService.java`
- **What it is:** RequestService
- **Main function/role:** Business rules for filing a request. The controller collects the form; this class decides whether it is valid and owns the transaction.
- **Key parts:** validates request fields, stores photo, creates request + history/attachment, logs/audits/notifies.

### `service/ScheduleService.java`
- **What it is:** ScheduleService
- **Main function/role:** Service class for schedule business logic; validates input and coordinates DAOs. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `service/Session.java`
- **What it is:** Session
- **Main function/role:** Holds the signed-in user for the lifetime of the desktop client.

### `service/SlaService.java`
- **What it is:** SlaService
- **Main function/role:** Checks SLA deadlines for active requests and escalates breached ones. Escalation is idempotent: a request is escalated once (escalated_at).

### `service/StatusFlow.java`
- **What it is:** StatusFlow
- **Main function/role:** The status workflow of a maintenance request, in one place so the detail screen, the service, and any future report agree on what is legal.

### `service/UserService.java`
- **What it is:** UserService
- **Main function/role:** Admin user management and account-request approval.

### `service/ValidationException.java`
- **What it is:** ValidationException
- **Main function/role:** A rule the user can fix, such as a missing field. The message is written to be shown directly in the form.

## Controllers (UI Screens)
Role: Controllers connect the UI (FXML screens) to services/DAOs. They read user input, validate/show messages, and display results.

### `controller/AuditLogController.java`
- **What it is:** AuditLogController
- **Main function/role:** Displays audit trail records for accountability and security review. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/DashboardController.java`
- **What it is:** DashboardController
- **Main function/role:** Dashboard. Administrators and the maintenance head see the whole school; maintenance personnel see only the tasks assigned to them.

### `controller/EquipmentController.java`
- **What it is:** EquipmentController
- **Main function/role:** Lists/manages equipment records and QR/asset actions. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/EquipmentFormController.java`
- **What it is:** EquipmentFormController
- **Main function/role:** Form controller for creating/updating equipment records. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/FacilitiesController.java`
- **What it is:** FacilitiesController
- **Main function/role:** Facility registry: search, filter by condition, add/edit/archive/restore. Admin and Maintenance Head can manage; others would not reach this screen.

### `controller/FacilityFormController.java`
- **What it is:** FacilityFormController
- **Main function/role:** Add/edit form for a facility. The dialog owns save/cancel; this controller only collects and pre-fills values.

### `controller/LoginController.java`
- **What it is:** LoginController
- **Main function/role:** Sign-in screen. The role always comes from the database — the user never chooses it here.

### `controller/PartFormController.java`
- **What it is:** PartFormController
- **Main function/role:** Add/edit form for a part. The dialog owns save/cancel; this controller only collects and pre-fills values. Numeric parsing is deliberately forgiving so

### `controller/PartsController.java`
- **What it is:** PartsController
- **Main function/role:** Parts inventory: search, filter low stock, add/edit/archive/restore. Admin and Maintenance Head can manage stock; personnel consume parts from

### `controller/ProfileController.java`
- **What it is:** ProfileController
- **Main function/role:** Backs the self-service profile page.

### `controller/RegisterController.java`
- **What it is:** RegisterController
- **Main function/role:** Public account-request form. Nothing here creates a user directly: a valid submission becomes a pending request that an administrator approves.

### `controller/ReportsController.java`
- **What it is:** ReportsController
- **Main function/role:** Generates/exports maintenance reports and summaries. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/RequestDetailController.java`
- **What it is:** RequestDetailController
- **Main function/role:** The read-heavy detail screen for one maintenance request: information, status timeline, comments, attachments, and the actions the signed-in role

### `controller/RequestFormController.java`
- **What it is:** RequestFormController
- **Main function/role:** The New Request form. It only collects values; {@code RequestService} decides whether they are acceptable and owns the insert.

### `controller/RequestsController.java`
- **What it is:** RequestsController
- **Main function/role:** The request list. One controller serves all three audiences; the scope decides which rows are fetched and which columns make sense.

### `controller/ScheduleFormController.java`
- **What it is:** ScheduleFormController
- **Main function/role:** Form controller for creating/updating maintenance schedules. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/SchedulesController.java`
- **What it is:** SchedulesController
- **Main function/role:** Lists preventive maintenance schedules. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/ShellController.java`
- **What it is:** ShellController
- **Main function/role:** The application frame: sidebar navigation, top bar, and the content area where each screen is loaded.

### `controller/UserFormController.java`
- **What it is:** UserFormController
- **Main function/role:** Form controller for creating/updating user accounts. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/UsersController.java`
- **What it is:** UsersController
- **Main function/role:** Admin user management list (accounts, roles, status). Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `controller/WorkloadController.java`
- **What it is:** WorkloadController
- **Main function/role:** Shows maintenance workload distribution/assignments. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

## Utilities
Role: Utility classes provide shared helpers (QR, 2FA, config helpers, session, dialogs, email, validation).

### `util/AlertUtil.java`
- **What it is:** AlertUtil
- **Main function/role:** Utility/helper class for alert util functionality. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `util/Appearance.java`
- **What it is:** Appearance
- **Main function/role:** Applies the per-user look to the application root.

### `util/AssetTagDialog.java`
- **What it is:** AssetTagDialog
- **Main function/role:** Shows a printable QR asset tag for a facility or equipment item.

### `util/AuditDiff.java`
- **What it is:** AuditDiff
- **Main function/role:** Builds simple old/new diff payloads for audit_logs.

### `util/Avatars.java`
- **What it is:** Avatars
- **Main function/role:** Turns a user's optional photo into a round avatar node.

### `util/BrandPanel.java`
- **What it is:** BrandPanel
- **Main function/role:** The green-and-gold school panel shared by the sign-in and registration screens. Building it once in code keeps the two pages visually identical:

### `util/CsvUtil.java`
- **What it is:** CsvUtil
- **Main function/role:** Small CSV reader/writer with RFC4180-style quoting.

### `util/DonutChart.java`
- **What it is:** DonutChart
- **Main function/role:** A small donut chart drawn on a Canvas. JavaFX has no built-in donut, and a Canvas keeps it crisp at any window size.

### `util/EmailVerifier.java`
- **What it is:** EmailVerifier
- **Main function/role:** Owns the one-time e-mail code used by the registration form.

### `util/FloatingWindow.java`
- **What it is:** FloatingWindow
- **Main function/role:** Moves the floating settings panel by a screen-space delta.

### `util/Format.java`
- **What it is:** Format
- **Main function/role:** Utility/helper class for format functionality. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `util/Icons.java`
- **What it is:** Icons
- **Main function/role:** Small line icons drawn as SVG paths so they render identically on every PC regardless of which fonts are installed. Paths are 24x24 Material

### `util/Lockout.java`
- **What it is:** Lockout
- **Main function/role:** A small, UI-agnostic throttle for the sign-in and registration forms.

### `util/PasswordPolicy.java`
- **What it is:** PasswordPolicy
- **Main function/role:** One place for the account rules so the sign-in screen, the registration form and the profile page all behave the same way.

### `util/QrCode.java`
- **What it is:** QrCode
- **Main function/role:** QR Code generator for DEIHS MMS asset tags and LAN portal links. Delegates to the bundled Nayuki QR-Code-generator (MIT) for correct encoding.
- **Key parts:** encodes text/URL into QR matrix and JavaFX image; used by asset tags and portal QR.

### `util/RequestCells.java`
- **What it is:** RequestCells
- **Main function/role:** Cell factories shared by every request table so badges and priorities look identical across screens.

### `util/SmtpMailer.java`
- **What it is:** SmtpMailer
- **Main function/role:** A deliberately small SMTP client for the verification code.

### `util/TwoFactorAuth.java`
- **What it is:** TwoFactorAuth
- **Main function/role:** Minimal TOTP (RFC 6238) + recovery-code helpers for local 2FA. No external OTP dependency: uses HMAC-SHA1 and Base32.
- **Key parts:** generate secret, verify TOTP code, generate/consume recovery codes (hashed).

### `util/ViewLoader.java`
- **What it is:** ViewLoader
- **Main function/role:** Utility/helper class for view loader functionality. Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).

### `util/qrcodegen/BitBuffer.java`
- **What it is:** BitBuffer
- **Main function/role:** An appendable sequence of bits (0s and 1s). Mainly used by {@link QrSegment}.

### `util/qrcodegen/DataTooLongException.java`
- **What it is:** DataTooLongException
- **Main function/role:** Thrown when the supplied data does not fit any QR Code version. Ways to handle this exception include: <ul>

### `util/qrcodegen/QrCode.java`
- **What it is:** QrCode
- **Main function/role:** A QR Code symbol, which is a type of two-dimensional barcode. Invented by Denso Wave and described in the ISO/IEC 18004 standard.
- **Key parts:** encodes text/URL into QR matrix and JavaFX image; used by asset tags and portal QR.

### `util/qrcodegen/QrSegment.java`
- **What it is:** QrSegment
- **Main function/role:** A segment of character/binary/control data in a QR Code symbol. Instances of this class are immutable.

## Panel Explanation Tip (Simple)
- **Controller:** "This handles the screen and button actions."
- **Service:** "This applies rules/validation and business logic."
- **DAO:** "This saves/reads data from MySQL using SQL."
- **Model:** "This stores/represents the data."
- **Util:** "This is a helper, like QR generation or 2FA."