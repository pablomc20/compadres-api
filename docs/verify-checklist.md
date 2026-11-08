# Checklist de hallazgos de `docs/verify.md`

Seguimiento de la validación del contrato backend/frontend. Cada punto se atiende de forma independiente.

- [x] **1. Autorización por proyecto en contratos y pagos** — evitar que un usuario autenticado consulte información financiera ajena.
- [x] **2. Contrato de URLs de imágenes públicas** — `filePath`, `medPath` y `thumbPath` son rutas relativas completas y deben usarse directamente.
- [ ] **3. Respuesta de imágenes de proyecto** — devolver rutas utilizables por el frontend o documentar formalmente cómo construirlas.
- [ ] **4. Migraciones Flyway deshabilitadas** — definir y validar la estrategia de migración en despliegue.
- [ ] **5. `forgot-password` documenta un `resetCode` que el backend no devuelve**.
- [ ] **6. Unificar `paid` e `isPaid` en respuestas de pagos**.
- [ ] **7. Documentar/corregir la creación de proyectos sin contrato** — actualmente inicia como `DELIVERED`.
- [ ] **8. Precisar cuándo se exige evidencia fotográfica en la máquina de estados**.
- [ ] **9. Definir el orden de `statusHistory`** — documentación ascendente, backend descendente.
- [ ] **10. Definir el criterio de publicación de proyectos en `/public/projectlist`**.
- [ ] **11. Verificar la implementación real de caché de catálogos**.

## Estado

- Hallazgos identificados: 11
- Atendidos: 2
- En progreso: 0
- Siguiente: 3
