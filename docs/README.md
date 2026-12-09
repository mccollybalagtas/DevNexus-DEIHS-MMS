# DEIHS MMS Docs

Organized documentation for the DEIHS MMS capstone.

## Folders

- `defense/` — defense presentation materials
  - `DEIHS_MMS_Defense_15_Canva.pptx` / `.pdf` — 15-slide Canva-style defense deck (slide 8 is a blank flowchart to fill in)
  - `DEIHS_MMS_Panel_QA_and_6Member_Script.pdf` — strict panel Q&A (best answers) + 6-member PPT script
  - `DEIHS_MMS_Panel_QA_and_6Member_Script.docx` / `.md` — editable versions
  - `DEIHS_MMS_Defense_Script_25min.md` — 25-minute defense script
  - `SLIDE_PLAN_15.md` — 15-slide plan
  - `DEIHS_MMS_Code_Explanation_Guide.pdf` / `.docx` / `.md` — per-file code explanation for members
  - `DEIHS_MMS_Database_Terminal_Guide.pdf` / `.docx` / `.md` — terminal-only database start/import/connect procedure

- `documentation/` — system documentation
  - `DEIHS_MMS_Documentation.docx` — APA-formatted, 75 pages, unnumbered front matter (title page through List of Figures), body numbered i–lxvi from Chapter 1 to the last page, verified LoT/LoF page numbers
  - `DEIHS_MMS_Documentation.pdf` — rendered copy of the final DOCX

- `security/` — security notes
  - `SECURITY_HARDENING.md`

- `assets/` — images/screenshots/QR
  - `DEIHS_MMS_Portal_QR.png`
  - `login-screen.png`

- `videos/` — setup/tutorial videos

## Main project folders (repo root)

- `src/` — Java source code (JavaFX + services + DAO + web portal)
- `database/` — SQL schema (`deihs_mms.sql`)
- `docs/` — documentation and defense files
- `logs/` — local runtime logs
- `target/` — Maven build output (generated)
- `run.sh` / `run.bat` — launch scripts
- `pom.xml` — Maven build config
