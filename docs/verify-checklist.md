# Checklist de hallazgos de `docs/verify.md`

Seguimiento de la validación del contrato backend/frontend. Cada punto se atiende de forma independiente.

- [x] **1. Autorización por proyecto en contratos y pagos** — evitar que un usuario autenticado consulte información financiera ajena.
- [x] **2. Contrato de URLs de imágenes públicas** — `filePath`, `medPath` y `thumbPath` son rutas relativas completas y deben usarse directamente.
- [x] **3. Respuesta de imágenes de proyecto** — documentada la construcción de `/images/file/{filename}_{variant}{ext}`.
- [~] **4. Migraciones Flyway deshabilitadas — OMITIDO** — decisión intencional: el despliegue usa `schema_base.sql` completo como fuente de verdad.
- [x] **5. `forgot-password` documenta un `resetCode` que el backend no devuelve** — especificado que el código llega por correo y no forma parte de la respuesta HTTP.
- [x] **6. Diferencia `paid`/`isPaid` en respuestas de pagos** — los endpoints directos usan `paid`; `ProjectDetailsResponse` usa `isPaid`. El frontend debe normalizar ambos.
- [x] **7. Creación de proyectos con o sin contrato** — verificado: sin contrato inicia en `DELIVERED` y no persiste contrato; con contrato inicia en `NOT_APPLIED` y persiste contrato.
- [x] **8. Evidencia fotográfica en la máquina de estados** — al avanzar desde `ASSEMBLED` o `FINISHED`, las evidencias se asocian como `CLIENT` y son visibles para el cliente participante, pero no públicamente.
- [x] **9. Orden de `statusHistory`** — documentado: el backend devuelve el más reciente primero; el frontend debe invertirlo para la línea cronológica.
- [x] **10. Implementar el criterio de publicación del portafolio** — el personal controla `visibleInPortfolio` mediante `PUT /projects/{projectId}/portfolio-visibility`; el endpoint público exige `DELIVERED` y la existencia de imágenes no es requisito.
- [x] **11. Verificar la implementación real de caché de catálogos** — los cinco catálogos usan `@Cacheable` en sus lecturas y `@CacheEvict(allEntries = true)` en altas, cambios y bajas. La implementación actual es local en memoria por instancia, sin TTL ni sincronización distribuida; quedó documentado como limitación operativa.

## Estado

- Hallazgos identificados: 11
- Atendidos: 10
- Omitidos: 1
- En progreso: 0
- Siguiente: Ninguno
