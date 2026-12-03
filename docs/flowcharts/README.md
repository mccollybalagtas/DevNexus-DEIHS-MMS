# DEIHS MMS Formal System Flowcharts

A set of eleven A3 drawing sheets that document the complete behavior of the
DEIHS Maintenance Management System. The sheets use standard flowchart
symbols (terminators, processes, decisions, I/O parallelograms, databases,
documents, and on/off-page connectors) plus a state diagram and a domain-level
data map.

## Sheet index

| # | File stem | Scope |
|---|-----------|-------|
| 01 | `00_Master_System_Flowchart` | End-to-end master flow: login, role menu, all modules, audit, logout |
| 02 | `01_Authentication_Accounts` | Login, lockout, forced password change, registration, user management, profile |
| 03 | `02_Request_Submission_Assignment` | Request filing, validation, photo, assignment, reassignment, work queue |
| 04 | `03_Work_Execution_Closure` | Work logging, parts consumption, cost approval, completion, closure, reopen |
| 05 | `04_Facilities_Equipment_QR` | Facility and equipment registry, QR label generation, scan-to-request |
| 06 | `05_Preventive_Maintenance` | PM schedules, due detection, work-order generation, manual completion |
| 07 | `06_Parts_Inventory_Checklists` | Parts catalog, receiving, stock adjustment, low-stock alerts, checklists |
| 08 | `07_Reports_Dashboard_Governance` | Dashboard KPIs, reports, CSV/PDF export, audit log, notifications, SLA |
| 09 | `08_Backup_Settings_LAN` | Backup, restore, settings, SMTP, LAN server, multi-PC access |
| 10 | `09_Request_Status_States` | Request lifecycle state diagram with role rules |
| 11 | `10_Data_Flow_Database` | Domain-level data flow and runtime schema map (23 tables + 1 view) |

The merged deliverable is [`../DEIHS_MMS_Flowcharts.pdf`](../DEIHS_MMS_Flowcharts.pdf)
(11 A3 pages: 1, 10 and 11 landscape; 2-9 portrait).

## Rendering

Requirements: Graphviz (`dot`), `rsvg-convert`, and Python 3.10+.

```bash
cd docs/flowcharts
python3 build_flowcharts.py                  # all sheets
python3 build_flowcharts.py 00_Master_System_Flowchart   # one sheet
```

Each run writes `<stem>.dot`, `.svg`, `.pdf`, and a 300-dpi `.png` next to the
scripts. Rebuild the merged PDF after rendering:

```bash
pdfunite 00_Master_System_Flowchart.pdf 01_Authentication_Accounts.pdf \
  02_Request_Submission_Assignment.pdf 03_Work_Execution_Closure.pdf \
  04_Facilities_Equipment_QR.pdf 05_Preventive_Maintenance.pdf \
  06_Parts_Inventory_Checklists.pdf 07_Reports_Dashboard_Governance.pdf \
  08_Backup_Settings_LAN.pdf 09_Request_Status_States.pdf \
  10_Data_Flow_Database.pdf ../DEIHS_MMS_Flowcharts.pdf
```

## Implementation notes

- `flowlib.py` owns sheet geometry, the title block, legend, and the
  Graphviz-to-SVG composition. One sheet unit is 1/200 inch, so the PDF is
  true A3 and the PNG is 300 dpi.
- `build_flowcharts.py` defines every sheet. Helper functions:
  `n()` node, `e()` orthogonal edge, `bar()` fork/join bar, `chain()` linear
  sequence, `cluster()` subgraph.
- Orthogonal routes use `xlabel`; the state and data sheets switch to
  `splines="spline"` so ordinary edge labels stay centred on the curve.
- Detail sheets 2-9 render on A3 portrait; the master, state, and data sheets
  use A3 landscape.
