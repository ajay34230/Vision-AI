# UI_SCREEN_MATRIX.md

Screens and major groups currently in MainActivity (chat-first since 2026-12-04):
- Chat (start screen): top bar, conversation drawer, pinned composer, model sheet, inline team progress, inline images
- Images
- Agent tools (agent controls moved out of chat)
- Home (Projects › Start)
- Projects
- Files / Editor
- Agent
- Models
- Providers
- Skills
- Build
- GitHub
- History
- Preview
- Settings
- Activity
- Onboarding

Each screen needs states: loading, empty, content, error, retry; navigation, scroll, keyboard, accessibility and theme coverage. Device verification pending.