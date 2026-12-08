# DEIHS MMS — Capstone Defense Presentation Script (25 Minutes)

**Deck:** `DEIHS_MMS_Defense_15_Canva.pptx` (15 slides)  
**Total time:** 25:00 (maximum)  
**Presenters:** Balagtas Mc. Colly T., [Student 2], [Student 3], [Student 4]  
**Note:** Replace `[Student 2/3/4]` with real names. Adjust lines to your natural speaking style, but keep the timing.

## Timing Overview

| # | Slide | Time | Cumulative |
|---|---|---:|---:|
| 1 | Title Page | 0:45 | 0:45 |
| 2 | Background of the Study | 1:30 | 2:15 |
| 3 | Problem and Objectives | 1:45 | 4:00 |
| 4 | Scope and Delimitation | 1:15 | 5:15 |
| 5 | Related Literature & Existing Systems | 1:30 | 6:45 |
| 6 | Agile Development Methodology | 1:30 | 8:15 |
| 7 | System Architecture | 1:45 | 10:00 |
| 8 | System Flowchart | 2:00 | 12:00 |
| 9 | ERD and Database Design | 1:30 | 13:30 |
| 10 | System Features and Modules | 1:30 | 15:00 |
| 11 | System Interface Screenshots | 1:30 | 16:30 |
| 12 | Actual System Demonstration | 3:00 | 19:30 |
| 13 | Testing and Results | 1:45 | 21:15 |
| 14 | Conclusions and Recommendations | 1:30 | 22:45 |
| 15 | Thank You / Q&A | 2:15 | 25:00 |

---

## Slide 1 — Title Page (0:45)
**Cue:** Stand confidently, face the panel, wait for the title slide to display.

**Script:**
"Good day, respected panelists, our adviser Mr. Ryan John D. Delos Santos, and everyone present. We are [group name/team], and we are pleased to present our capstone project entitled *DEIHS Maintenance Management System: A Desktop-Based Maintenance Management System for Dasmariñas East Integrated High School*.

I am [Presenter 1], together with [Presenter 2], [Presenter 3], and [Presenter 4]. This system was developed to improve how school maintenance requests and records are handled. We will walk you through the problem, our solution, the system design, a live demonstration, and our testing results."

**Transition:** "To begin, let us discuss the background of our study."

---

## Slide 2 — Background of the Study (1:30)
**Cue:** Point to the problem bullets, then the proposed-system callout.

**Script:**
"Dasmariñas East Integrated High School maintains classrooms, laboratories, offices, and equipment that are used every day. When these assets fail or need repair, timely reporting and proper tracking are important to avoid class disruption and safety risks.

Currently, maintenance concerns are often reported verbally, on paper, or through chat messages. Because of this, it becomes difficult to track the status of requests, identify who is assigned, monitor repair costs, and keep complete records. Important details can be lost or become inconsistent over time.

To address this, we developed the DEIHS Maintenance Management System, or DEIHS MMS. It is a centralized desktop application for submitting, assigning, monitoring, and documenting maintenance requests. The system was built using Java 21, JavaFX 21, and MySQL/MariaDB. Its goal is to give the school a more organized, traceable, and reliable maintenance process."

**Transition:** "From this situation, we identified the specific problems and objectives of the study."

---

## Slide 3 — Problem and Objectives (1:45)
**Cue:** Left side = problem; right side = objectives.

**Script:**
"Our study focused on five main problems. First, the school needs a centralized way to report and record maintenance requests. Second, it is difficult to track request status, staff assignment, and overdue work. Third, there is a need for role-based access so users only perform actions appropriate to their role. Fourth, the school needs reliable reports and audit records. And fifth, there is no single system that manages maintenance schedules, school assets, and parts inventory together.

Based on these problems, our general objective was to develop a desktop Maintenance Management System for DEIHS.

Our specific objectives were: to provide secure login with role-based access; to allow request submission with attachments; to implement an assignment and status workflow; to maintain records for assets, schedules, and parts; and to provide dashboards, audit logs, and CSV/PDF reports. These objectives guided the features we built in the system."

**Transition:** "Next, let us define the scope and delimitation of the project."

---

## Slide 4 — Scope and Delimitation (1:15)
**Cue:** Emphasize scope first, then clearly state limitations.

**Script:**
"The scope of DEIHS MMS covers the core maintenance operations of the school. It includes account management, approval, and role-based access; request submission, assignment, and tracking; facilities and equipment records with QR tags; preventive maintenance schedules; parts and inventory tracking; and system features such as dashboard monitoring, reports, audit logs, and backup.

For the delimitation, the system is a desktop application, not a full mobile application. It is designed for school LAN use, not cloud or public hosting. Email notifications and Google sign-in require proper credentials and configuration. The system does not handle payment processing or procurement, and it requires a properly configured MySQL or MariaDB server. These boundaries kept the project focused on the school's maintenance workflow."

**Transition:** "We also reviewed related literature and existing systems to support our design."

---

## Slide 5 — Related Literature and Existing Systems (1:30)
**Cue:** Top cards = concepts; table = comparison.

**Script:**
"Our design was informed by three key concepts. First, CMMS literature shows that centralized requests, work orders, and asset history improve maintenance tracking. Second, Role-Based Access Control, or RBAC, ensures that users can only perform actions allowed by their role. Third, ISO/IEC 25010 provided the quality characteristics we used as the basis for our evaluation criteria.

We also compared existing approaches. Manual logbooks are simple but easily lost and do not provide real-time status. Spreadsheets can store records, but they have weak role control and become inconsistent. Generic ticketing systems can track issues, but they are not designed for school-specific needs like facilities, equipment, preventive schedules, and parts tracking.

The gap we found is that these options do not combine school-specific asset management, preventive scheduling, parts tracking, and role-based workflows in one system. DEIHS MMS addresses that gap as a LAN-based desktop application."

**Transition:** "To build the system, we followed an Agile development approach."

---

## Slide 6 — Agile Development Methodology (1:30)
**Cue:** Walk through phases 01–06 quickly.

**Script:**
"We used the Agile development methodology, which allowed us to build the system in small, manageable increments.

In the Requirements phase, we identified pain points, user roles, and needed reports. In Planning, we prioritized the core workflow and modules. During Design, we prepared the database schema, FXML screens, and system diagrams. In Implementation, we developed the controllers, services, and DAOs. In Testing, we conducted functional tests and role-based verification. Finally, in Review, we packaged the application and completed the documentation.

The system was built incrementally, starting with the database and login, then the request workflow, followed by assets, schedules, reports, and finally security and UI enhancements.

Our tools included Java 21, JavaFX 21, FXML, MySQL/MariaDB, Maven, HikariCP, jBCrypt, and PDFBox. The system was evaluated by four user groups: Administrator, Maintenance Head, Maintenance Personnel, and Teacher/Staff."

**Transition:** "Now let us look at the system architecture."

---

## Slide 7 — System Architecture (1:45)
**Cue:** Point to the architecture diagram.

**Script:**
"This slide shows the layered architecture of DEIHS MMS. The system follows a clear flow: the FXML View handles the user interface, the Controller manages user actions, the Service layer applies business rules and permissions, the DAO handles database operations, and MySQL stores the system data.

We separated these layers so that the system is easier to maintain and secure. Important rules and permissions are enforced in the service layer, not just in the interface.

For deployment, the system runs on client PCs connected through the school LAN to a central MySQL server. Attachments and backups are stored in shared storage. For security and reliability, we used BCrypt password hashing, HikariCP connection pooling, and audit logging. This design supports controlled access, consistent data handling, and maintainable code."

**Transition:** "Next is the system flowchart, which shows the actual process flow of a maintenance request."

---

## Slide 8 — System Flowchart (2:00)
**Cue:** Point to the flowchart you pasted into this slide. Explain the flow from start to end.

**Script (use/adapt based on your actual flowchart):**
"This slide shows the system flowchart of DEIHS MMS. It illustrates the end-to-end process of how a maintenance request moves through the system.

The process starts when a user logs in. The system checks the account credentials and role. If the user is a Teacher or Staff member, they can submit a maintenance request with the issue details and an optional photo attachment.

Once submitted, the request is recorded in the system and becomes visible to the Maintenance Head or Administrator. The Maintenance Head reviews the request, sets its priority, and assigns it to Maintenance Personnel. The assigned personnel then performs the task and updates the request status, such as in progress or completed, while logging work details and parts used when applicable.

After completion, the request history, comments, attachments, and audit trail remain stored in the system. Administrators and authorized users can then view dashboards and generate reports. This flow ensures that every request is tracked from submission to closure."

**Transition:** "To support this process, we designed the database structure shown in the ERD."

---

## Slide 9 — ERD and Database Design (1:30)
**Cue:** Point to the ERD and the table groups.

**Script:**
"This slide presents our Entity Relationship Diagram and database design. The database uses 23 tables and 1 view, named `vw_request_overview`, to support the full maintenance workflow.

The core tables handle users, roles, maintenance requests, request status history, and maintenance records. Asset tables manage facilities, equipment, and maintenance schedules. Inventory tables cover parts, part receivings, and request parts. Support tables include attachments, comments, notifications, audit logs, SLA policies, checklists, and app settings.

We designed the database with foreign-key integrity, history tables, parameterized SQL, and an overdue view. This structure helps maintain accurate records, prevents invalid data relationships, and supports reporting and auditing."

**Transition:** "With this design in place, we implemented the following system modules."

---

## Slide 10 — System Features and Modules (1:30)
**Cue:** Scan the module list; end with the role summary.

**Script:**
"DEIHS MMS is organized into ten main modules. These include Authentication and Accounts, Dashboard, Maintenance Requests, Facilities, Equipment, Preventive Maintenance, Parts and Inventory, Reports and Analytics, Audit Log, and Notifications and Settings.

The Authentication module handles approval, verification, and account lockout. The Dashboard provides role-aware KPIs and recent activity. Maintenance Requests manage the full workflow, including SLA, approvals, and attachments. Facilities and Equipment modules store asset records, condition, lifecycle details, and QR tags. Preventive Maintenance converts schedules into work orders. Parts and Inventory track stock, receiving, and usage. Reports provide CSV and PDF exports, while the Audit Log keeps an append-only record of actions.

Access is role-based: the Administrator has full access; the Maintenance Head manages requests, schedules, and reports; Maintenance Personnel handles assigned tasks; and Teachers or Staff can submit and view their own requests."

**Transition:** "Let us now show the actual system interface."

---

## Slide 11 — System Interface Screenshots (1:30)
**Cue:** Point to each screenshot briefly.

**Script:**
"Here are key screens from the working desktop application.

The Login screen includes password visibility toggle, remember-me, and verification notices. The Dashboard shows pending, in-progress, overdue, and completed indicators. The Requests screen allows filtering by status, priority, and asset. The Request Detail screen shows assignment, history, comments, and attachments. The Reports screen supports date-range filtering, charts, and CSV/PDF export. The Inventory screen displays stock levels, reorder warnings, and parts used.

Other screens such as facilities, equipment, schedules, workload, users, audit, and profile are also available and included in our documentation appendix."

**Transition:** "We will now proceed with the actual system demonstration."

---

## Slide 12 — Actual System Demonstration (3:00)
**Cue:** Run the live demo. If demo fails, use the fallback video in `docs/videos/`.

**Script (before demo):**
"For our live demonstration, we will show the complete maintenance request workflow in about three minutes."

**Demo flow (narrate while doing):**
1. "First, a Teacher or Staff user signs in and submits a maintenance request, including a photo of the issue."
2. "Next, the Maintenance Head reviews the request, sets the priority, and assigns it to maintenance personnel."
3. "Then, the assigned personnel opens the task, updates the status, and logs the work done and parts used."
4. "After that, the request is marked completed. We can view the request history, comments, and audit trail."
5. "Finally, the dashboard reflects the updated status, and we export a report as CSV or PDF."

**Script (after demo):**
"That completes the end-to-end workflow, from request submission to reporting."

**Fallback line (only if needed):**
"Since the live environment is not available right now, we will show the recorded walkthrough from our documentation videos."

**Transition:** "After building the system, we conducted testing to verify its functionality."

---

## Slide 13 — Testing and Results (1:45)
**Cue:** Point to the 18/18, 6 criteria, 4 roles.

**Script:**
"For testing, we prepared 18 functional test cases covering the major modules of the system. All 18 out of 18 functional test cases passed.

The test areas included authentication and validation, request submission and workflow, and assets, reports, and security-related features. We also prepared six UAT criteria based on ISO/IEC 25010 and identified four user roles for evaluation: Administrator, Maintenance Head, Maintenance Personnel, and Teacher/Staff.

We also prepared integration tests. However, database-dependent integration cases require a live MySQL instance to be fully executed.

For User Acceptance Testing, the questionnaire is ready, but the actual respondent ratings are still to be collected. We are reporting this honestly, so no UAT scores are fabricated in this presentation."

**Transition:** "Based on our development and testing, here are our conclusions and recommendations."

---

## Slide 14 — Conclusions and Recommendations (1:30)
**Cue:** Left = conclusions, right = recommendations.

**Script:**
"In conclusion, DEIHS MMS provides a centralized way to track maintenance requests and replace informal reporting. Role-based access limits users to actions appropriate to their duties. Audit logs and reports improve transparency and accountability. The system's modular design also supports future upgrades.

Our recommendations are to conduct the actual UAT with the target users, deploy the system on the school LAN with proper backup configuration, validate SMTP, Google sign-in, and shared storage in the live environment, and train users with a short manual per role. Future improvements may include mobile access and more advanced analytics.

Overall, all five objectives were met in development testing, while UAT ratings remain pending."

**Transition:** "That ends our presentation."

---

## Slide 15 — Thank You / Q&A (2:15)
**Cue:** Smile, thank the panel, and prepare for questions.

**Script:**
"Thank you for listening to our presentation. We are now ready to answer your questions and receive your feedback."

**If no question is asked immediately:**
"We can also demonstrate any specific module again, such as request tracking, reports, audit logs, or the database structure, if you would like."

### Common Q&A Prompts (quick answers)

- **Why desktop and not web/mobile?** "We focused on a LAN-based desktop solution for controlled school use, simpler deployment, and offline/local network operation."
- **How is security handled?** "We use role-based access, BCrypt password hashing, parameterized SQL, and audit logging."
- **What happens if the database is unavailable?** "The system requires a configured MySQL/MariaDB server; for deployment we recommend backups and proper server setup."
- **Is UAT completed?** "The UAT instrument is prepared, but actual respondent ratings are still to be collected; functional development tests passed."
- **Can the system generate reports?** "Yes, it supports dashboard views and CSV/PDF report exports."

---

## Delivery Tips (to stay within 25 minutes)

- Speak at a steady pace: about 120–130 words per minute.
- Assign slide owners (example): Presenter 1 = Slides 1–4, Presenter 2 = Slides 5–8, Presenter 3 = Slides 9–12, Presenter 4 = Slides 13–15.
- Keep the demo to **3 minutes max**. Practice the exact clicks.
- If running long, shorten Slides 5, 10, and 11.
- Do not read every bullet word-for-word; explain the meaning.
- Keep answers during Q&A short (30–60 seconds each).
