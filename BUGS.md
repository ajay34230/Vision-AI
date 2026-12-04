# BUGS.md

Bugs found in Vision itself while building the APK testing engine (Stage T), and their status.
Bugs the engine finds in apps under test go into that run's report, not here.

| ID | Found in | Description | Status |
|---|---|---|---|
| V-T1 | T11 review | Approval dialog for a device command could open behind the app under test, so a run would wait unseen. | FIXED: Vision comes to the front to ask; no answer in 5 minutes = denied. |
| V-T2 | T11 review | Shizuku's binder arrives after start, so the Testing page could show "not running" until Check again was tapped. | FIXED: refreshes on Shizuku binder received/dead (listeners removed on destroy); permission listener removes itself. |
| V-T3 | T09 screenshot | Empty log box drawn as a blank bordered strip. | FIXED: hidden when empty. |
