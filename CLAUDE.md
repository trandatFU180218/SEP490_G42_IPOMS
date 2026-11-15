Đọc AGENTS.md trước. Backend: Spring Boot 3.3 / Java 21 (theo `backend/pom.xml` của develop).

@AGENTS.md
@docs/conventions.md

# Riêng cho Claude Code

- Nối API cho một domain: `/wire-api <domain>` (lệnh ở `.claude/commands/wire-api.md`, làm theo `docs/prompts/wire-api.md`).
- So type FE với OpenAPI của BE (BE là chuẩn): làm theo `docs/prompts/check-contract.md`.
- Mọi quy ước nối API nằm ở `docs/api-wiring-guide.md`; không chép lại vào đây.
