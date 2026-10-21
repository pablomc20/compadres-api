## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

When the user types `/graphify`, use the installed graphify skill or instructions before doing anything else.

Rules:
- When graphify-out/graph.json exists, run `graphify query "<question>"` before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. Read raw files only for lines the graph or an earlier read already located. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- Dirty graphify-out/ files are expected after hooks or incremental updates; dirty graph files are not a reason to skip graphify. Only skip graphify if the task is about stale or incorrect graph output, or the user explicitly says not to use it.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.

### Notas de este proyecto (Compadres API)

- `GRAPHIFY_BACKEND=none` está exportado en `~/.bashrc`. Este proyecto NO usa ningún LLM: el grafo se construye solo con tree-sitter (AST local). No hay que borrar ni configurar Ollama.
- Para refrescar el grafo tras editar código usa `graphify update .` (solo AST, preserva los nodos semánticos de los .md).
- NO uses `graphify extract . --force` aquí: fuerza a saltar la caché semántica y, sin backend LLM, pierde los 3 nodos de documentación (`docs/arquitectura-y-migracion.md`, `GEMINI.md`, `AGENTS.md`). Un `graphify extract .` sin `--force` los conserva desde la caché.
- `graphify cluster-only .` y `graphify label .` sí requieren LLM para nombrar comunidades. Con `GRAPHIFY_BACKEND=none` se quedan en "Community N" sin nombre; es aceptable.
