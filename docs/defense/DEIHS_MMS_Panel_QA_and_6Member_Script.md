# DEIHS MMS Capstone Defense — Panel Q&A + 6-Member Script

**Project:** Development of a Web-Based Maintenance Management System (DEIHS MMS)  
**School:** Dasmariñas East Integrated High School  
**Use:** Strict panel defense preparation (Q&A + PPT script)  
**Deck:** 15-slide Canva-style defense deck

---

## 6-Member Presentation Script (25 minutes total)

**Timing rule:** 25:00 maximum. If panel interrupts, skip parenthetical examples and keep the bold key point.

| Member | Role | Slides | Time |
|---|---|---:|---:|
| Member 1 | Introduction / Problem / Objectives | 1-3 | 4:00 |
| Member 2 | Scope / SDLC / Tech Stack | 4-6 | 4:00 |
| Member 3 | Design / Flowchart / System Features | 7-9 | 4:30 |
| Member 4 | Testing / ISO 25010 / UAT | 10-11 | 4:00 |
| Member 5 | Implementation / Security / QR-LAN Portal Demo Flow | 12-13 + demo notes | 4:30 |
| Member 6 | Conclusion / Recommendations / Closing Q&A lead | 14-15 | 4:00 |

### Member 1 (4:00) — Slides 1-3
**Slide 1 — Title (0:30)**  
“Good day, honorable panelists. We are Team DevNexus, and this is our capstone project, the Development of a Web-Based Maintenance Management System for Dasmariñas East Integrated High School. Our system digitalizes school maintenance reporting, assignment, tracking, and documentation.”

**Slide 2 — Background of the Study (1:45)**  
“DEIHS handles facility and equipment concerns daily, but reporting and tracking were often manual and scattered through paper, verbal reports, or chat messages. This causes delayed action, lost requests, unclear accountability, and no centralized history. Our proposed solution is DEIHS MMS: a role-based system where staff can submit requests, maintenance heads can assign tasks, personnel can update work status, and administrators can monitor records, reports, and audit trails.”

**Slide 3 — General and Specific Objectives (1:45)**  
“Our general objective is to develop a web-based maintenance management system that improves reporting, tracking, and management of maintenance activities. Specifically, the system allows secure role-based login, request submission with details and photos, task assignment, status monitoring, asset/equipment record management, report generation, QR scan-to-request access through a LAN portal, and audit logging for accountability.”

### Member 2 (4:00) — Slides 4-6
**Slide 4 — Scope and Limitations (1:20)**  
“The scope includes account management, maintenance request workflow, facility/equipment records, QR asset tags, LAN web portal access, reports, and audit trails for DEIHS. Limitations: it is designed for school LAN/local deployment, requires the host app/server and database to be running, QR access depends on the same network and correct portal IP, and advanced features like full public-cloud deployment or SMS notifications are outside the current scope.”

**Slide 5 — Methodology: Modified Waterfall SDLC (1:20)**  
“We used a Modified Waterfall SDLC. We gathered requirements through school process analysis, designed the database/UI/workflow, developed modules in iterations, tested features, then deployed and documented the system. The modified approach allowed us to go back and refine modules when issues were found, such as QR generation and portal access.”

**Slide 6 — Technology Stack (1:20)**  
“The system uses Java 21 and JavaFX for the desktop application, MySQL/MariaDB for the database, JDBC/DAO/service layers for data processing, BCrypt for password hashing, TOTP-based 2FA for added security, and an embedded Java HTTP server for the LAN web portal. QR codes are generated for assets and scan into the portal request flow.”

### Member 3 (4:30) — Slides 7-9
**Slide 7 — Design and Diagram (1:30)**  
“Our design includes role-based interfaces for Administrator, Maintenance Head, Maintenance Personnel, and Teacher/Staff. The design focuses on simple forms, clear request status, searchable records, and report/audit visibility. We also prepared supporting diagrams such as ERD, DFD, and use case based on the documentation.”

**Slide 8 — System Flowchart (1:30)**  
“This slide is reserved for our system flowchart. [Member points to the manually placed flowchart.] The flow starts with user login, role validation, and dashboard access. Staff submits a request or scans a QR; the request is saved to MySQL; the Maintenance Head reviews and assigns it; Personnel updates progress; Admin monitors reports, audit logs, and records.”

**Slide 9 — System Features (1:30)**  
“Main features include secure login with role access, maintenance request submission, assignment and status tracking, facility and equipment management, QR code generation/scanning, LAN web portal request submission with photo upload, dashboard/report summaries, and audit logging. The QR feature helps users open the correct asset/request form quickly.”

### Member 4 (4:00) — Slides 10-11
**Slide 10 — Software Evaluation: ISO 25010 (2:00)**  
“We evaluated the system using ISO/IEC 25010 quality characteristics: functional suitability, performance efficiency, compatibility, usability, reliability, security, maintainability, and portability. Our goal was to confirm the system performs the needed functions, is usable by school staff, protects accounts/data, and can be maintained and deployed in the school environment.”

**Slide 11 — UAT (2:00)**  
“For UAT, respondents evaluate the system based on actual tasks such as login, request submission, assignment, status update, QR scanning, and report viewing. We present UAT results only from actual collected responses. [If pending, say:] UAT is currently pending/ongoing, so we are not fabricating scores; the final mean and interpretation will be based on completed respondent evaluations.”

### Member 5 (4:30) — Slides 12-13 + Demo Notes
**Slide 12 — Implementation / Before-After Comparison (1:30)**  
“Before DEIHS MMS, requests could be untracked and hard to monitor. After implementation, requests are encoded in one system with ticket/status history, assigned personnel, attachments, and reports. This improves accountability, visibility, and response tracking.”

**Slide 13 — Major Output / Demo (2:00)**  
“Our major outputs are the desktop system and LAN web portal. [Demo flow:] A user scans the asset QR, the portal opens on the same LAN, the user logs in, the request form is prefilled, a damage photo can be dragged/uploaded with preview, and the request is submitted. In the desktop app, admins/maintenance staff can view status, timeline, and attachments.”

**Security/Technical note to mention (1:00, if asked)**  
“For security, passwords are BCrypt-hashed, 2FA uses TOTP 6-digit codes with recovery codes, failed logins are lockout-limited, sessions use HttpOnly/SameSite cookies and CSRF checks, and actions are audit-logged. The QR fix replaced a faulty encoder so scanners can read the code correctly.”

### Member 6 (4:00) — Slides 14-15
**Slide 14 — Conclusion and Recommendations (2:30)**  
“In conclusion, DEIHS MMS provides a centralized maintenance workflow for DEIHS, improving request tracking, accountability, and reporting. Recommendations include full UAT completion, dedicated server deployment with fixed IP/domain, HTTPS certificate for portal, enforcing 2FA policy for admins, regular DB backups, and future enhancements such as notifications, mobile app/PWA, and analytics.”

**Slide 15 — Closing (1:30)**  
“That concludes our presentation. DEIHS MMS shows how a school maintenance process can be digitalized into a secure, trackable, and practical system. We are ready for your questions.”

---

## Strict Panel Q&A — Best Answers

### A. Project / Scope
**Q: What exact problem does your system solve?**  
**A:** It solves untracked maintenance reporting. Before, requests could be lost in paper/chat. DEIHS MMS centralizes request submission, assignment, status tracking, photo evidence, and audit history.

**Q: Why not Google Forms + Sheets?**  
**A:** Forms can collect requests, but our system supports role-based workflow: assignment, status lifecycle, request history, asset linking, QR scan prefill, attachments, audit logs, and maintenance-specific reports.

**Q: Who are the users?**  
**A:** School Administrator, Maintenance Head, Maintenance Personnel, and Teacher/Staff. Each role has different permissions.

**Q: What is out of scope?**  
**A:** Public internet SaaS deployment, SMS/email-heavy automation (unless configured), full inventory/ERP, and campus-wide multi-server rollout. Current scope is DEIHS LAN/local workflow.

### B. Architecture / Technology
**Q: Why JavaFX desktop + web portal?**  
**A:** Desktop is stable for school office use and local DB access. The embedded portal gives mobile QR access without deploying a separate web server.

**Q: Why MySQL?**  
**A:** It supports structured relational records, multi-user access, SQL queries, and transaction-based request storage.

**Q: What happens if the host PC closes?**  
**A:** The desktop app and embedded portal stop. The database is also unavailable if hosted on that same machine. Production fix: dedicated server/fixed host.

**Q: What is the portal built with?**  
**A:** Java’s embedded `HttpServer` serving HTML/CSS/JS pages, connected to the same services/DAOs.

### C. Database / Data
**Q: How do you prevent invalid data?**  
**A:** Service-layer validation + DB constraints/foreign keys + prepared statements.

**Q: Where are images stored?**  
**A:** Image files are stored in the attachments directory; the database stores attachment metadata (filename, path, size, MIME type, request/user reference).

**Q: What if file is deleted?**  
**A:** The DB record still exists; the system should show file unavailable. Improvement: integrity checks/shared storage/backups.

**Q: How are passwords stored?**  
**A:** BCrypt hashes, not plain text.

**Q: How to backup?**  
**A:** MySQL dump/export + attachment folder backup. Restore test should be done regularly.

### D. Workflow
**Q: Explain request lifecycle.**  
**A:** Staff submits request (Pending) → Maintenance Head assigns personnel → Personnel updates In Progress/On Hold/Completed → Admin/Head closes/reviews. Status history records each change.

**Q: What validations exist?**  
**A:** Required title/description/category/priority, facility or equipment must be selected, target date cannot be past, photo must be image and <=10MB.

**Q: Can staff view others’ requests?**  
**A:** No, staff access is limited to their own requests; admins/heads have broader visibility.

### E. QR / LAN Portal
**Q: What does QR contain?**  
**A:** When portal is running, it contains a LAN URL like `http://<PC-LAN-IP>:<port>/scan?type=...&code=...`. If portal is off, it falls back to plain asset text.

**Q: Why was QR unreadable before?**  
**A:** The old encoder had QR encoding logic bugs (format bits/version/block handling). We replaced it with a correct QR generator and regenerated the QR.

**Q: Why did it load black/long on phone?**  
**A:** Network reachability issue: phone and PC were not on the same LAN/subnet, or firewall blocked the port. It worked after same-network/firewall fix.

**Q: Will it work outside school Wi-Fi?**  
**A:** Not by default. It’s LAN-only. External access needs VPN/public hosting + HTTPS and hardening.

**Q: What if IP changes?**  
**A:** Regenerate QR or use reserved static IP/hostname.

**Q: Can QR be faked?**  
**A:** Yes, QR is just data. Security relies on login, RBAC, CSRF/session checks, and server-side validation.

### F. Security (Hard)
**Q: How do you secure login?**  
**A:** BCrypt password hashing, role-based access, failed-attempt lockout, optional TOTP 2FA with recovery codes, and audit logging.

**Q: Explain 2FA.**  
**A:** TOTP (RFC 6238) generates a 6-digit code every 30 seconds in an authenticator app. User enters password + current code. Recovery codes are one-time emergency backup.

**Q: Why not SMS OTP?**  
**A:** TOTP needs no telecom service, works offline, and avoids SIM-swap/SMS delivery issues.

**Q: Is 2FA for all users?**  
**A:** It is per-user (can be enabled per account). Recommendation: enforce for admin/maintenance head.

**Q: What if phone is lost?**  
**A:** Use a recovery code, then regenerate codes or re-enroll 2FA.

**Q: What prevents brute force?**  
**A:** Lockout after repeated failures (set to 5 minutes), BCrypt slowing password cracking, and 2FA when enabled.

**Q: SQL injection?**  
**A:** Parameterized prepared statements in DAO layer.

**Q: XSS?**  
**A:** User input is escaped before HTML rendering.

**Q: CSRF?**  
**A:** Session-bound CSRF token is required on POST forms.

**Q: Session security?**  
**A:** Server-side sessions, HttpOnly + SameSite cookie, idle/max timeout.

**Q: Upload security?**  
**A:** Accepts image types only, 10MB limit, sanitized filename, server-side checks. Improvement: content re-encoding/malware scanning.

**Q: HTTP or HTTPS?**  
**A:** Supports HTTP on LAN and HTTPS config with keystore. Recommendation: enable HTTPS for real deployment.

### G. Testing / UAT
**Q: How did you test it?**  
**A:** Module tests/smoke tests: login, role access, request CRUD flow, QR generation/scan redirect, photo upload preview, portal access, 2FA/lockout, build/package.

**Q: Why did `mvn test` show errors earlier?**  
**A:** Integration test needed a live DB connection; environment DB was not configured at that moment. Compile/package passed.

**Q: What is your UAT score?**  
**A:** Only report actual collected UAT results. If pending, say “UAT pending; no fabricated scores.”

### H. Hard “Trap” Questions
**Q: Biggest weakness?**  
**A:** LAN dependency and host availability. If the host PC/IP goes down, portal QR access fails. Fix: dedicated host, static IP, monitoring, backups.

**Q: What if someone tampers URL IDs?**  
**A:** Server-side role/ownership checks block unauthorized access.

**Q: What if clock is wrong for TOTP?**  
**A:** Codes fail. Fix: automatic time sync (NTP) on server and phone.

**Q: What if admin forgets password and no 2FA recovery?**  
**A:** Controlled DB/admin recovery procedure is needed (documented emergency reset).

**Q: Can this handle multiple schools?**  
**A:** Not in current scope. Needs multi-tenant design, central hosting, stronger ops/security.

**Q: Why should panel trust this is secure?**  
**A:** We implemented baseline controls (hashing, RBAC, audit logs, 2FA, lockout, CSRF, validation) and we acknowledge remaining hardening items (HTTPS, enforced MFA policy, backups, monitoring).

---

## Demo Checklist (for panel)
1. Show login (role-based).
2. Show request list/details/timeline.
3. Generate QR (asset tag).
4. Scan QR on same LAN -> portal opens.
5. Login on portal (show 2FA if enabled).
6. Upload damage photo (drag/drop preview) -> submit.
7. Show submitted request in desktop app with attachment.

## Emergency Demo Backup
- If QR/network fails: open portal URL manually on same LAN.
- If 2FA phone fails: use recovery code (backup) or demo account with prepared authenticator.
- If DB fails: show screenshots/video backup and explain recovery steps.
