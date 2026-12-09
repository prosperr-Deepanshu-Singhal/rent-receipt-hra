# Documentation

| Document | What it covers |
| --- | --- |
| [system-design.md](system-design.md) | Problem, goals, architecture, components, key decisions, trade-offs, scaling |
| [lld.md](lld.md) | Low-level design: packages, classes, layers, request lifecycle, AI, security |
| [sequence-diagrams.md](sequence-diagrams.md) | Sequence diagram for every flow: start-up, session, AI upload, validation, receipts, HRA, lead, PDF, verify, admin |
| [flowchart.md](flowchart.md) | Full flowchart of the app, including errors and optional steps |
| [database.md](database.md) | Tables, relations, constraints, migrations |
| [api.md](api.md) | Every REST endpoint with examples and status codes |

## Diagrams (Excalidraw)

Open any file at **[excalidraw.com](https://excalidraw.com)** → menu → **Open** → pick the file. Edit, then save it back to the same file and commit it.

| File | Shows |
| --- | --- |
| [diagrams/architecture.excalidraw](diagrams/architecture.excalidraw) | Containers and how they connect |
| [diagrams/backend-layers.excalidraw](diagrams/backend-layers.excalidraw) | Spring Boot layers and call direction |
| [diagrams/user-flow.excalidraw](diagrams/user-flow.excalidraw) | The user's journey, step by step |
| [diagrams/request-sequence.excalidraw](diagrams/request-sequence.excalidraw) | The three API calls behind "Get my receipts" |
| [diagrams/er-diagram.excalidraw](diagrams/er-diagram.excalidraw) | Database tables and relations |

The Markdown files contain Mermaid diagrams, which GitHub draws directly on the page.

## Keeping docs up to date

When behaviour changes, update the matching document and diagram in the same commit (new endpoint → `api.md` + `sequence-diagrams.md`, new table → `database.md` + `er-diagram.excalidraw`).
