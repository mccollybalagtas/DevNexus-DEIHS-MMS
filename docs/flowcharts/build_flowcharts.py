#!/usr/bin/env python3
"""Build the formal DEIHS MMS flowchart sheet set.

Each sheet is a Graphviz body composed onto an A3 drawing sheet by
``flowlib.render_sheet``.  Run with no arguments to render every sheet, or
pass one or more sheet stems to render a subset.

    python3 build_flowcharts.py                 # all sheets
    python3 build_flowcharts.py 00_Master...    # one sheet
"""
from __future__ import annotations

import sys
from pathlib import Path

from flowlib import e, n, render_sheet

OUT = Path(__file__).resolve().parent
TOTAL = 11


def bar(node_id: str, width: float) -> str:
    """A fork/join synchronisation bar."""
    return (
        f'  "{node_id}" [shape=rect, style=filled, fillcolor="#111827", '
        f'color="#111827", label="", width={width}, height=0.10, '
        f'fixedsize=false];'
    )


def chain(*ids: str, **attrs) -> str:
    return "\n".join(e(a, b, **attrs) for a, b in zip(ids, ids[1:]))


def cluster(name: str, label: str, color: str, nodes: list[str]) -> str:
    return "\n".join([
        f'  subgraph cluster_{name} {{',
        f'    label=<<B>{label}</B>>; labeljust=l; fontsize=13;',
        f'    style="rounded,filled"; fillcolor="#F8FAFC"; color="{color}"; penwidth=1.6;',
        '    margin=12;',
        *["  " + x for x in nodes],
        '  }',
    ])


# ---------------------------------------------------------------------------
# Sheet 01 - Master system flow
# ---------------------------------------------------------------------------
def sheet_master() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("login", "Display Login Screen", "Username + password", kind="io"),
        n("auth", "Authenticate User", "AuthService.login()", "bcrypt compare · audit", kind="service"),
        n("authd", "Credentials valid?", kind="decision"),
        n("fail", "Show Error", "Increment failed attempts", kind="process"),
        n("locked", "Account locked?", kind="decision"),
        n("lock", "Lock Account 15 min", "Audit LOGIN_FAILED", kind="process"),
        n("load", "Load User, Role & Menu", "Role read from DB · permitted menu built", "ADMIN · MAINT_HEAD · PERSONNEL · STAFF", kind="service"),
        n("dash", "MAIN DASHBOARD", "KPI cards · alerts · module launcher", "role-scoped data", kind="process"),
        bar("fork", 11.4),
        n("req", "Request Management", "Submit · Validate · Assign|Track · Execute · Close", "STAFF submit · HEAD assign", kind="process"),
        n("fac", "Facilities & Equipment", "Registry · QR labels|Condition · History", "ADMIN · MAINT_HEAD", kind="process"),
        n("sch", "Schedules & PM", "Recurring plans · Due dates|Generate work orders", "ADMIN · MAINT_HEAD", kind="process"),
        n("part", "Parts & Inventory", "Stock · Receive · Consume|Low-stock alerts", "ADMIN · HEAD · PERSONNEL", kind="process"),
        n("adm", "Reports & Administration", "Reports · Audit · Users|Backup · Settings", "ADMIN · MAINT_HEAD", kind="process"),
        bar("join", 11.4),
        n("audit", "Write Audit Log", "and in-app notifications", kind="db"),
        n("logout", "Log out?", kind="decision"),
        n("end", "END SESSION", kind="end"),
        "",
        e("start", "login"),
        e("login", "auth"),
        e("auth", "authd"),
        e("authd", "fail", "No"),
        e("fail", "locked"),
        e("locked", "lock", "Yes"),
        e("lock", "end"),
        e("locked", "login", "No - retry", style="dashed", constraint="false"),
        e("authd", "load", "Yes"),
        e("load", "dash"),
        e("dash", "fork"),
        e("fork", "req"), e("fork", "fac"), e("fork", "sch"), e("fork", "part"), e("fork", "adm"),
        e("req", "join"), e("fac", "join"), e("sch", "join"), e("part", "join"), e("adm", "join"),
        e("join", "audit"),
        e("audit", "logout"),
        e("logout", "dash", "No - return", style="dashed", constraint="false"),
        e("logout", "end", "Yes"),
        "",
        '  {rank=same; req; fac; sch; part; adm;}',
        '  {rank=same; join; audit;}',
    ])
    return body, dict(rankdir="TB", nodesep=0.34, ranksep=0.40, fontsize=10.5)


# ---------------------------------------------------------------------------
# Sheet 02 - Authentication, accounts and profile
# ---------------------------------------------------------------------------
def sheet_auth() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("login", "Open Login Screen", "username + password", kind="io"),
        n("auth", "Authenticate", "AuthService.login()", "bcrypt compare · audit", kind="service"),
        n("ok", "Credentials valid?", kind="decision"),
        n("fail", "Increment failed_attempts", "show generic error", kind="process"),
        n("max", "5 failures?", kind="decision"),
        n("lock", "Lock 15 minutes", "audit LOGIN_FAILED", kind="process"),
        n("reset", "Reset failed_attempts", "on successful login", kind="process"),
        n("chg", "Password change required?", kind="decision"),
        n("force", "Force Change Password", "validate · bcrypt · UPDATE hash", kind="io"),
        n("load", "Load Role & Permissions", "roles · users tables", kind="db"),
        n("active", "Account active?", kind="decision"),
        n("deny", "Deny Access + Audit", kind="process"),
        n("dash", "Open Role-Based Dashboard", "menu filtered by role", kind="process"),
        bar("fork", 8.6),
        n("reg", "Registration Request", "STAFF self-register|validate school ID + email", kind="process"),
        n("otp", "Email OTP Verification", "account_requests.email_verified", kind="io"),
        n("approve", "Admin Review / Approved?", "account_requests decision", kind="decision"),
        n("reject", "Reject + Notify", "audit decision", kind="process"),
        n("create", "Create User with Role", "INSERT users + audit", kind="db"),
        n("users", "User Management", "create · edit · deactivate|reset password", kind="process"),
        n("profile", "Profile & Password", "edit info · change password", kind="process"),
        bar("join", 8.6),
        n("audit", "Audit Log", "every write recorded", kind="db"),
        n("end", "END SESSION", kind="end"),
        "",
        chain("start", "login", "auth", "ok"),
        e("ok", "fail", "No"),
        e("fail", "max"),
        e("max", "lock", "Yes"),
        e("lock", "end"),
        e("max", "login", "No - retry", style="dashed", constraint="false"),
        e("ok", "reset", "Yes"),
        e("reset", "chg"),
        e("chg", "force", "Yes"),
        e("force", "load"),
        e("chg", "load", "No"),
        e("load", "active"),
        e("active", "deny", "No"),
        e("deny", "end"),
        e("active", "dash", "Yes"),
        e("dash", "fork"),
        e("fork", "reg"), e("fork", "users"), e("fork", "profile"),
        e("reg", "otp"), e("otp", "approve"),
        e("approve", "reject", "No"), e("reject", "end"),
        e("approve", "create", "Yes"), e("create", "join"),
        e("users", "join"), e("profile", "join"),
        e("join", "audit"), e("audit", "end"),
        "",
        '  {rank=same; reg; users; profile;}',
        '  {rank=same; fork; dash;}',
    ])
    return body, dict(rankdir="TB", nodesep=0.36, ranksep=0.40, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 03 - Request submission and assignment
# ---------------------------------------------------------------------------
def sheet_requests() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("dash", "Staff Dashboard", "role-scoped", kind="process"),
        n("form", "New Request Form", "title · category · facility/equipment|priority · description · photo", kind="io"),
        n("valid", "Validate Fields", "RequestService.validate()", "required · length · lookup", kind="service"),
        n("ok", "Valid?", kind="decision"),
        n("err", "Show Field Errors", "keep entered values", kind="process"),
        n("save", "Save Request + Photo", "status PENDING · history entry|attachment stored", kind="db"),
        n("audit", "Audit + Notify Heads", "CREATE_REQUEST · new-request alert", kind="process"),
        n("ticket", "Show Ticket Number", "confirmation screen", kind="io"),
        n("list", "Open Request List / Detail", "filter · search · header · history", kind="process"),
        n("view", "Can view?", kind="decision"),
        n("denied", "Access Denied", "audit attempt", kind="process"),
        n("assign", "Assign to Personnel", "select active PERSONNEL", kind="manual"),
        n("aok", "Assignee valid?", kind="decision"),
        n("aerr", "Show Assignment Error", "role / active / not found", kind="process"),
        n("update", "UPDATE Assignee + Status", "PENDING -> ASSIGNED", kind="db"),
        n("hist2", "History + Notify Assignee", "ASSIGNED entry · work alert", kind="process"),
        n("queue", "Personnel Work Queue", "own assigned requests", kind="process"),
        n("end", "END", kind="end"),
        "",
        chain("start", "dash", "form", "valid", "ok"),
        e("ok", "err", "No"),
        e("err", "form", style="dashed", constraint="false"),
        e("ok", "save", "Yes"),
        chain("save", "audit", "ticket", "list", "view"),
        e("view", "denied", "No"), e("denied", "end"),
        e("view", "assign", "Yes"),
        e("assign", "aok"),
        e("aok", "aerr", "No"),
        e("aerr", "assign", style="dashed", constraint="false"),
        e("aok", "update", "Yes"),
        chain("update", "hist2", "queue", "end"),
        "",
        n("note", "Reassignment", "allowed while PENDING, ASSIGNED,|IN_PROGRESS or ON_HOLD", kind="note"),
        e("list", "note", style="dotted", arrowhead="none"),
    ])
    return body, dict(rankdir="TB", nodesep=0.40, ranksep=0.40, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 04 - Work execution, cost approval and closure
# ---------------------------------------------------------------------------
def sheet_execution() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("open", "Personnel Opens Request", "assigned work only", kind="process"),
        n("mine", "Assigned to me?", kind="decision"),
        n("deny", "Deny Access", kind="process"),
        n("begin", "Start Work", "IN_PROGRESS · started_at", kind="process"),
        n("log", "Log Work Details", "actions · downtime → maintenance_records", kind="io"),
        n("parts", "Record Parts Used", "select part + quantity", kind="io"),
        n("stock", "Stock sufficient?", kind="decision"),
        n("perr", "Show Stock Error", "no negative stock", kind="process"),
        n("cost", "Compute Combined Cost", "labor + parts + fees", kind="service"),
        n("thr", "Cost >= threshold?", kind="decision"),
        n("reqappr", "Request Approval + Notify", "approval PENDING · heads alerted", kind="process"),
        n("apprd", "Approved?", kind="decision"),
        n("blocked", "Block Completion", "approval required", kind="process"),
        n("chk", "Checklist complete?", kind="decision"),
        n("done", "Mark COMPLETED", "finished_at · notify requester", kind="process"),
        n("review", "Head Reviews / Close?", "cost · records · checklist", kind="decision"),
        n("closed", "Set CLOSED", "audit + notify", kind="db"),
        n("reopen", "Reopen IN_PROGRESS", "issue found", kind="process"),
        n("end", "END", kind="end"),
        "",
        chain("start", "open", "mine"),
        e("mine", "deny", "No"), e("deny", "end"),
        e("mine", "begin", "Yes"),
        chain("begin", "log", "parts", "stock"),
        e("stock", "perr", "No"), e("perr", "end"),
        e("stock", "cost", "Yes"),
        e("cost", "thr"),
        e("thr", "chk", "No"),
        e("thr", "reqappr", "Yes"),
        chain("reqappr", "apprd"),
        e("apprd", "blocked", "No"), e("blocked", "end"),
        e("apprd", "chk", "Yes"),
        e("chk", "blocked", "No"),
        e("chk", "done", "Yes"),
        e("done", "review"),
        e("review", "reopen", "No"),
        e("reopen", "begin", style="dashed", constraint="false"),
        e("review", "closed", "Yes"),
        e("closed", "end"),
    ])
    return body, dict(rankdir="TB", nodesep=0.40, ranksep=0.38, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 05 - Facilities, equipment and QR labels
# ---------------------------------------------------------------------------
def sheet_assets() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("role", "ADMIN or MAINT_HEAD?", kind="decision"),
        n("view", "View-Only Registry", "search + open records", kind="process"),
        bar("fork", 9.0),
        n("fac", "Facilities Module", "create · edit · archive", kind="process"),
        n("fform", "Facility Form", "name · location · category|condition · notes", kind="io"),
        n("fval", "Valid facility?", kind="decision"),
        n("ferr", "Show Errors", kind="process"),
        n("fsave", "Save Facility", "facilities table + audit", kind="db"),
        n("eq", "Equipment Module", "tag · name · facility|status · acquisition date", kind="process"),
        n("eform", "Equipment Form", "validate tag uniqueness", kind="io"),
        n("eval", "Valid equipment?", kind="decision"),
        n("eerr", "Show Errors", kind="process"),
        n("esave", "Save Equipment", "equipment table + audit", kind="db"),
        n("qr", "QR Label Module", "one label per equipment tag", kind="process"),
        n("gen", "Generate QR Label", "encode equipment ID / URL", kind="process"),
        n("print", "Print / Affix Label", "physical asset tagging", kind="manual"),
        n("scan", "Scan QR Code", "camera or handheld scanner", kind="io"),
        n("tag", "Tag recognised?", kind="decision"),
        n("notfound", "Show Not Found", "offer manual search", kind="process"),
        n("edetail", "Open Equipment Detail", "specs · facility · status", kind="process"),
        n("history", "Show Maintenance History", "requests · records · schedules", kind="process"),
        n("prefill", "Prefill New Request", "equipment + facility set", kind="process"),
        bar("join", bar),
        n("audit", "Audit Log", "all writes", kind="db"),
        n("end", "END", kind="end"),
        "",
        chain("start", "role"),
        e("role", "view", "No"), e("view", "end"),
        e("role", "fork", "Yes"),
        e("fork", "fac"), e("fork", "eq"), e("fork", "qr"),
        e("fac", "fform"), e("fform", "fval"),
        e("fval", "ferr", "No"), e("ferr", "fform", style="dashed", constraint="false"),
        e("fval", "fsave", "Yes"), e("fsave", "join"),
        e("eq", "eform"), e("eform", "eval"),
        e("eval", "eerr", "No"), e("eerr", "eform", style="dashed", constraint="false"),
        e("eval", "esave", "Yes"), e("esave", "join"),
        e("qr", "gen"), e("gen", "print"), e("print", "scan"), e("scan", "tag"),
        e("tag", "notfound", "No"), e("notfound", "end"),
        e("tag", "edetail", "Yes"), chain("edetail", "history", "prefill"),
        e("prefill", "join", style="dashed"),
        e("join", "audit"), e("audit", "end"),
        "",
        '  {rank=same; fac; eq; qr;}',
    ])
    return body, dict(rankdir="TB", nodesep=0.38, ranksep=0.40, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 06 - Preventive maintenance schedules and work orders
# ---------------------------------------------------------------------------
def sheet_schedules() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("role", "ADMIN or MAINT_HEAD?", kind="decision"),
        n("view", "View Schedules", "read-only calendar", kind="process"),
        n("list", "Schedules List", "active · due date · assignee", kind="process"),
        n("act", "Choose Action", kind="decision"),
        n("form", "Schedule Form", "title · asset · frequency|next due · assignee", kind="io"),
        n("val", "Valid schedule?", kind="decision"),
        n("err", "Show Errors", kind="process"),
        n("save", "Save Schedule", "maintenance_schedules + audit", kind="db"),
        n("find", "Find Due Schedules", "active AND next_due <= today", kind="service"),
        n("any", "Any due?", kind="decision"),
        n("none", "No Work Orders", "nothing to generate", kind="process"),
        n("loop", "For Each Due Schedule", "ordered by next_due", kind="process"),
        n("wo", "Create PENDING Work Order", "new maintenance_request", kind="db"),
        n("link", "Link last_request_id", "schedule -> work order", kind="db"),
        n("adv", "Advance next_due", "by frequency", kind="process"),
        n("notify", "Notify Assignee + Heads", "preventive work order", kind="process"),
        n("more", "More due?", kind="decision"),
        n("mark", "Mark Done Manually", "advance next_due + audit", kind="process"),
        n("toggle", "Activate / Deactivate", "is_active + audit", kind="process"),
        n("audit", "Audit Log", "all writes", kind="db"),
        n("end", "END", kind="end"),
        "",
        chain("start", "role"),
        e("role", "view", "No"), e("view", "end"),
        e("role", "list", "Yes"),
        e("list", "act"),
        e("act", "form", "Create"),
        e("form", "val"),
        e("val", "err", "No"), e("err", "form", style="dashed", constraint="false"),
        e("val", "save", "Yes"), e("save", "audit"),
        e("act", "find", "Generate Due"),
        e("find", "any"),
        e("any", "none", "No"), e("none", "end"),
        e("any", "loop", "Yes"),
        chain("loop", "wo", "link", "adv", "notify", "more"),
        e("more", "loop", "Yes", style="dashed", constraint="false"),
        e("more", "end", "No"),
        e("act", "mark", "Mark Done"), e("mark", "audit"),
        e("act", "toggle", "Activate"), e("toggle", "audit"),
        e("audit", "end"),
        "",
        n("note", "Frequency values", "WEEKLY · MONTHLY · QUARTERLY ·|SEMIANNUAL · ANNUAL", kind="note"),
        e("form", "note", style="dotted", arrowhead="none"),
    ])
    return body, dict(rankdir="TB", nodesep=0.42, ranksep=0.40, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 07 - Parts, inventory and checklists
# ---------------------------------------------------------------------------
def sheet_parts() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("role", "ADMIN or MAINT_HEAD?", kind="decision"),
        n("view", "View Parts / Stock", "search · low-stock badge", kind="process"),
        n("list", "Parts List", "name · SKU · qty · reorder level", kind="process"),
        n("act", "Choose Action", kind="decision"),
        n("form", "Part Form", "name · SKU · unit · cost|reorder level", kind="io"),
        n("val", "Valid part?", kind="decision"),
        n("err", "Show Errors", kind="process"),
        n("save", "Save Part", "parts table + audit", kind="db"),
        n("rform", "Receiving Form", "qty · unit cost · supplier|reference no.", kind="io"),
        n("recv", "INSERT Receiving", "part_receivings", kind="db"),
        n("inc", "Increase Stock", "quantity += received", kind="db"),
        n("adj", "Adjust Stock", "set counted quantity", kind="process"),
        n("cons", "Consume for Request", "select part + quantity", kind="io"),
        n("qok", "Quantity <= stock?", kind="decision"),
        n("qerr", "Show Stock Error", "insufficient quantity", kind="process"),
        n("rp", "Record Usage + Decrement", "request_parts · stock -= used", kind="db"),
        n("thr", "Cost >= threshold?", "recompute labor + parts", kind="decision"),
        n("appr", "Request Approval", "high-cost workflow", kind="process"),
        n("low", "At or Below Reorder?", kind="decision"),
        n("alert", "Low-Stock Alert", "notify ADMIN / HEAD", kind="process"),
        n("tmpl", "Checklist Template + Attach", "items → request_checklists", kind="db"),
        n("tick", "Mark Items Done", "request_checklist_items", kind="db"),
        n("audit", "Audit Log", "all writes", kind="db"),
        n("end", "END", kind="end"),
        "",
        chain("start", "role"),
        e("role", "view", "No"), e("view", "end"),
        e("role", "list", "Yes"),
        e("list", "act"),
        e("act", "form", "Create / Edit"),
        e("form", "val"),
        e("val", "err", "No"), e("err", "form", style="dashed", constraint="false"),
        e("val", "save", "Yes"), e("save", "audit"),
        e("act", "rform", "Receive"),
        chain("rform", "recv", "inc", "audit"),
        e("act", "adj", "Adjust"), e("adj", "audit"),
        e("act", "cons", "Consume"),
        e("cons", "qok"),
        e("qok", "qerr", "No"), e("qerr", "cons", style="dashed", constraint="false"),
        e("qok", "rp", "Yes"),
        e("rp", "thr"),
        e("thr", "appr", "Yes"), e("appr", "low"),
        e("thr", "low", "No"),
        e("low", "alert", "Yes"), e("alert", "audit"),
        e("low", "audit", "No"),
        e("act", "tmpl", "Checklist"), chain("tmpl", "tick", "audit"),
        e("audit", "end"),
    ])
    return body, dict(rankdir="TB", nodesep=0.40, ranksep=0.38, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 08 - Reports, dashboard, audit, notifications and SLA
# ---------------------------------------------------------------------------
def sheet_governance() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("dash", "Load Dashboard", "role-scoped scope", kind="process"),
        n("kpi", "Run KPI Queries", "status counts · new today|due this week · low stock", kind="db"),
        n("render", "Render Cards + Charts", "JavaFX dashboard", kind="io"),
        bar("fork", 9.0),
        n("rep", "Reports Module: Filters", "ADMIN / MAINT_HEAD · date range|category · facility · status", kind="io"),
        n("tables", "Generate Report Tables", "ReportDao aggregation|by category · status · personnel", kind="service"),
        n("exp", "Export?", kind="decision"),
        n("csv", "Write CSV / PDF", "reports folder", kind="doc"),
        n("alog", "Audit Log Module: Filter", "ADMIN only · user · action · date", kind="io"),
        n("aentries", "View Audit Entries", "immutable trail", kind="db"),
        n("aexp", "Export?", kind="decision"),
        n("afile", "Write CSV", "audit export", kind="doc"),
        n("inbox", "Notification Inbox", "unread badge · notifications table", kind="process"),
        n("mark", "Mark Read / All Read", "update is_read", kind="db"),
        n("smtp", "SMTP configured?", kind="decision"),
        n("email", "Send Email Async", "best-effort delivery", kind="process"),
        n("inapp", "In-App Only", "queued in inbox", kind="process"),
        n("sla", "SLA Scheduler", "every 5 minutes", kind="process"),
        n("check", "Check Active vs target_hours", "sla_policies", kind="db"),
        n("breach", "Breached?", kind="decision"),
        n("esc", "Bump Priority + Notify", "escalation event", kind="process"),
        n("wait", "Continue Monitoring", "no action", kind="process"),
        bar("join", 9.0),
        n("audit", "Audit Log", "report + admin actions", kind="db"),
        n("end", "END", kind="end"),
        "",
        chain("start", "dash", "kpi", "render", "fork"),
        e("fork", "rep"), e("fork", "alog"), e("fork", "inbox"), e("fork", "sla"),
        chain("rep", "tables", "exp"),
        e("exp", "csv", "Yes"), e("csv", "audit"), e("exp", "audit", "No"),
        chain("alog", "aentries", "aexp"),
        e("aexp", "afile", "Yes"), e("afile", "audit"), e("aexp", "audit", "No"),
        chain("inbox", "mark", "smtp"),
        e("smtp", "email", "Yes"), e("email", "join"),
        e("smtp", "inapp", "No"), e("inapp", "join"),
        chain("sla", "check", "breach"),
        e("breach", "esc", "Yes"), e("esc", "join"),
        e("breach", "wait", "No"), e("wait", "join"),
        e("audit", "end"),
        e("join", "audit"),
        "",
        '  {rank=same; rep; alog; inbox; sla;}',
    ])
    return body, dict(rankdir="TB", nodesep=0.32, ranksep=0.34, fontsize=10, orientation="landscape")


# ---------------------------------------------------------------------------
# Sheet 09 - Backup, restore, settings and LAN deployment
# ---------------------------------------------------------------------------
def sheet_admin() -> tuple[str, dict]:
    body = "\n".join([
        n("start", "START", kind="terminator"),
        n("role", "ADMIN?", kind="decision"),
        n("view", "View Settings", "read-only", kind="process"),
        n("console", "Admin Console", "backup · restore · settings · LAN", kind="process"),
        n("act", "Choose Action", kind="decision"),
        n("dump", "Run Database Backup", "mysqldump / built-in", kind="process"),
        n("verify", "Verify Dump", "size · header · checksum", kind="service"),
        n("valid", "Backup valid?", kind="decision"),
        n("bfail", "Log Failure + Alert", "no overwrite", kind="process"),
        n("store", "Store File + Checksum", "backup folder", kind="doc"),
        n("confirm", "Confirm Restore?", kind="decision"),
        n("cancel", "Cancel Restore", "no changes", kind="process"),
        n("stop", "Stop Application Writes", "maintenance mode", kind="process"),
        n("restore", "Restore Dump", "mysql client", kind="process"),
        n("rows", "Verify Row Counts", "critical tables", kind="service"),
        n("rok", "Restore OK?", kind="decision"),
        n("rollback", "Rollback + Alert", "restore safety copy", kind="process"),
        n("restart", "Restart Application", "reload connections", kind="process"),
        n("settings", "Edit Settings", "cost threshold · SLA|SMTP · school info", kind="io"),
        n("sval", "Valid settings?", kind="decision"),
        n("serr", "Show Errors", kind="process"),
        n("ssave", "Save app_settings", "update + audit", kind="db"),
        n("lan", "Start LAN Server", "embedded HTTP listener", kind="process"),
        n("port", "Port free?", kind="decision"),
        n("pchoose", "Choose Another Port", "retry bind", kind="process"),
        n("bind", "Bind 0.0.0.0", "LAN clients connect", kind="process"),
        n("clients", "Clients Use Shared DB", "multi-PC access", kind="io"),
        n("audit", "Audit Log", "all admin actions", kind="db"),
        n("end", "END", kind="end"),
        "",
        chain("start", "role"),
        e("role", "view", "No"), e("view", "end"),
        e("role", "console", "Yes"),
        e("console", "act"),
        e("act", "dump", "Backup"),
        chain("dump", "verify", "valid"),
        e("valid", "bfail", "No"), e("bfail", "end"),
        e("valid", "store", "Yes"), e("store", "audit"),
        e("act", "confirm", "Restore"),
        e("confirm", "cancel", "No"), e("cancel", "end"),
        e("confirm", "stop", "Yes"),
        chain("stop", "restore", "rows", "rok"),
        e("rok", "rollback", "No"), e("rollback", "end"),
        e("rok", "restart", "Yes"), e("restart", "audit"),
        e("act", "settings", "Settings"),
        e("settings", "sval"),
        e("sval", "serr", "No"), e("serr", "settings", style="dashed", constraint="false"),
        e("sval", "ssave", "Yes"), e("ssave", "audit"),
        e("act", "lan", "LAN"),
        e("lan", "port"),
        e("port", "pchoose", "No"), e("pchoose", "lan", style="dashed", constraint="false"),
        e("port", "bind", "Yes"), e("bind", "clients"), e("clients", "audit"),
        e("audit", "end"),
    ])
    return body, dict(rankdir="TB", nodesep=0.40, ranksep=0.38, fontsize=10)


# ---------------------------------------------------------------------------
# Sheet 10 - Request status state diagram
# ---------------------------------------------------------------------------
def sheet_state() -> tuple[str, dict]:
    def de(a: str, b: str, label: str | None = None) -> str:
        lab = f'label="{label}"' if label else ''
        return f'  "{a}" -> "{b}" [{lab}];'

    body = "\n".join([
        n("start", "", kind="point"),
        n("PENDING", "PENDING", "request filed", kind="state"),
        n("ASSIGNED", "ASSIGNED", "personnel chosen", kind="state"),
        n("IN_PROGRESS", "IN_PROGRESS", "work underway", kind="state"),
        n("ON_HOLD", "ON_HOLD", "waiting / blocked", kind="state"),
        n("COMPLETED", "COMPLETED", "work finished", kind="state"),
        n("CLOSED", "CLOSED", "verified + archived", kind="state"),
        n("REJECTED", "REJECTED", "not accepted", kind="state"),
        n("CANCELLED", "CANCELLED", "withdrawn", kind="state"),
        n("final", "", kind="final"),
        "",
        de("start", "PENDING"),
        de("PENDING", "ASSIGNED", "assign [HEAD / ADMIN]"),
        de("PENDING", "REJECTED", "reject + remarks"),
        de("PENDING", "CANCELLED", "cancel + remarks"),
        de("ASSIGNED", "IN_PROGRESS", "start [PERSONNEL]"),
        de("ASSIGNED", "ON_HOLD", "hold + remarks"),
        de("ASSIGNED", "CANCELLED", "cancel + remarks"),
        de("IN_PROGRESS", "ON_HOLD", "hold + remarks"),
        de("IN_PROGRESS", "COMPLETED", "finish"),
        de("ON_HOLD", "IN_PROGRESS", "resume"),
        de("ON_HOLD", "CANCELLED", "cancel + remarks"),
        de("COMPLETED", "CLOSED", "close [HEAD / ADMIN]"),
        de("COMPLETED", "IN_PROGRESS", "reopen"),
        de("CLOSED", "final"),
        de("REJECTED", "final"),
        de("CANCELLED", "final"),
        "",
        n("legend1", "Role rule", "PERSONNEL may only move their own work:|ASSIGNED -> IN_PROGRESS -> COMPLETED|plus hold / resume. Remarks are required|for REJECTED, ON_HOLD and CANCELLED.", kind="note"),
        n("legend2", "Terminal states", "CLOSED, REJECTED and CANCELLED|cannot leave their state.", kind="note"),
        "",
        '  {rank=sink; legend1; legend2;}',
    ])
    return body, dict(rankdir="TB", nodesep=0.55, ranksep=0.62, fontsize=10.5,
                      splines="spline")


# ---------------------------------------------------------------------------
# Sheet 11 - Data flow and database schema (domain map)
# ---------------------------------------------------------------------------
def sheet_data() -> tuple[str, dict]:
    """Domain-level ER map: every runtime table grouped by business area.

    Column-level detail lives in the documentation appendix, so this sheet
    stays readable at A3: one card per domain, table names inside, labelled
    flows between domains.
    """
    def de(a: str, b: str, label: str) -> str:
        return f'  "{a}" -> "{b}" [label="{label}"];'

    body = "\n".join([
        n("start", "DATA ENTRY POINTS", "Login · Request form · Asset form|Schedule form · Parts form · Admin console", kind="terminator"),
        n("identity", "IDENTITY & ACCESS", "roles · users · account_requests|app_settings", kind="process"),
        n("assets", "ASSETS & CATEGORIES", "maintenance_categories · facilities|equipment", kind="process"),
        n("planning", "PLANNING & SLA", "maintenance_schedules · sla_policies|checklist_templates|checklist_template_items", kind="process"),
        n("work", "MAINTENANCE WORK", "maintenance_requests · request_status_history|maintenance_records · attachments|request_comments · request_checklists|request_checklist_items", kind="process"),
        n("inventory", "INVENTORY", "parts · request_parts|part_receivings", kind="process"),
        n("gov", "GOVERNANCE", "audit_logs · notifications", kind="process"),
        n("view", "REPORTING VIEW", "vw_request_overview|joins request + requester + assignee|+ facility + equipment", kind="db"),
        "",
        de("start", "identity", "sign-in"),
        de("start", "assets", "asset records"),
        de("start", "planning", "PM plans"),
        de("identity", "work", "requester / assignee"),
        de("assets", "work", "facility / equipment"),
        de("assets", "planning", "asset to maintain"),
        de("planning", "work", "generates work order"),
        de("work", "inventory", "parts consumed"),
        de("work", "gov", "audit / notify"),
        de("identity", "gov", "actor identity"),
        de("work", "view", "read model"),
        de("inventory", "view", "cost roll-up"),
        "",
        n("note", "Runtime schema", "23 tables + 1 view · InnoDB · utf8mb4|14 base tables (SQL install) + 9 upgrade tables (SchemaUpgrade)|All writes are recorded in audit_logs.", kind="note"),
        "",
        '  {rank=same; identity; assets; planning;}',
        '  {rank=same; inventory; gov;}',
    ])
    return body, dict(rankdir="TB", nodesep=0.90, ranksep=0.70, fontsize=11,
                      orientation="landscape", splines="spline")


SHEETS = {
    "00_Master_System_Flowchart": (sheet_master, "Master System Flow", 1),
    "01_Authentication_Accounts": (sheet_auth, "Authentication, Accounts & Profile", 2),
    "02_Request_Submission_Assignment": (sheet_requests, "Request Submission & Assignment", 3),
    "03_Work_Execution_Closure": (sheet_execution, "Work Execution, Cost Approval & Closure", 4),
    "04_Facilities_Equipment_QR": (sheet_assets, "Facilities, Equipment & QR Labels", 5),
    "05_Preventive_Maintenance": (sheet_schedules, "Preventive Maintenance & Work Orders", 6),
    "06_Parts_Inventory_Checklists": (sheet_parts, "Parts, Inventory & Checklists", 7),
    "07_Reports_Dashboard_Governance": (sheet_governance, "Reports, Dashboard, Audit & SLA", 8),
    "08_Backup_Settings_LAN": (sheet_admin, "Backup, Restore, Settings & LAN", 9),
    "09_Request_Status_States": (sheet_state, "Request Status State Diagram", 10),
    "10_Data_Flow_Database": (sheet_data, "Data Flow & Database Schema", 11),
}


def main(argv: list[str]) -> int:
    wanted = set(argv) or set(SHEETS)
    rendered = []
    for stem, (fn, title, no) in SHEETS.items():
        if stem not in wanted:
            continue
        body, kw = fn()
        # Detail flows (sheets 2-9) run tall, so give them the taller A3
        # portrait canvas; the master, state and data sheets stay landscape.
        if 2 <= no <= 9:
            kw.setdefault("orientation", "portrait")
        info = render_sheet(body, OUT, stem, title, no, TOTAL, **kw)
        rendered.append(info)
        print(f"rendered {stem}: scale={info['scale']:.3f} "
              f"body={info['body_units'][0]:.0f}x{info['body_units'][1]:.0f}u")
    return 0 if rendered else 1


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
