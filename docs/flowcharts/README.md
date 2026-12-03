# DEIHS MMS System Flowchart

One concise, presentation-ready flowchart that explains how a maintenance
request moves through the DEIHS Maintenance Management System. It is written
for a non-technical audience: one main path, three Yes/No decisions, two short
correction loops, and one rejection branch.

Deliverable: [`../DEIHS_MMS_System_Flowchart.pdf`](../DEIHS_MMS_System_Flowchart.pdf)
(A4 portrait, 1 page) with a 300-dpi PNG preview in the same location.

## What the chart shows

| Step | Meaning |
|------|---------|
| **START** | The user opens the system. |
| **Log In** | Username and password are entered. |
| **Login valid?** | Yes continues; No shows an error and returns to Log In. |
| **Open Dashboard** | A role-based menu and alerts are displayed. |
| **Enter Request Details** | Location, problem, and photo are captured. |
| **Details complete?** | Yes continues; No asks for missing fields and returns. |
| **Submit for Review** | The Maintenance Head is notified. |
| **Request approved?** | Yes assigns work; No rejects the request and notifies the requester. |
| **Assign and Perform Work** | Personnel fix the issue and update status, parts, and cost. |
| **Complete, Close and Record** | Work is confirmed; reports and the audit trail are updated. |
| **END — Completed / Rejected** | The request finishes in one of two terminal states. |

Facilities, preventive-maintenance schedules, parts inventory, and reports are
supporting modules. They are summarized in the header note rather than drawn
as extra branches, so the chart stays readable.

## Rendering

Requirements: Graphviz (`dot`), `rsvg-convert`, and Python 3.10+.

```bash
cd docs/flowcharts
python3 build_system_flowchart.py
```

Each run writes `DEIHS_MMS_System_Flowchart.dot`, `.svg`, `.pdf`, and a 300-dpi
`.png` next to the script. Copy the PDF and PNG to `docs/` after rendering:

```bash
cp DEIHS_MMS_System_Flowchart.pdf DEIHS_MMS_System_Flowchart.png ../
```

## Implementation notes

- `build_system_flowchart.py` defines the flow, page chrome, and legend. One
  drawing unit is 1/200 inch, so the PDF is true A4 portrait.
- `flowlib.py` provides the shared Graphviz node/edge helpers and `dot_document`.
- The Graphviz body is composed onto the A4 sheet, then scaled to fit the
  window between the header and the legend.
- Every decision diamond has exactly two exits, labelled **Yes** and **No**.
  Correction paths are dashed red; the rejection path ends separately.
