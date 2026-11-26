# Guía de Integración Frontend (Next.js): Ordenamiento y Portada de Imágenes de Portafolio

Este documento especifica los cambios de contrato en la API de **Compadres API** para que el frontend en **Next.js** integre el ordenamiento de imágenes de tipo `PORTAFOLIO` por proyecto y utilice la imagen en primera posición (`displayOrder = 1`) como portada.

---

## 1. Resumen de cambios en el Backend

1. **Indexación automática al vincular**: cada vez que se vincula una imagen con `type: "PORTAFOLIO"` mediante `POST /projects/images/create`, el backend le asigna automáticamente la siguiente posición disponible (`1, 2, 3...`) según el orden de vinculación.
   - Si la imagen ya era `PORTAFOLIO` y se vuelve a enviar `POST /projects/images/create` (por ejemplo, para cambiar su visibilidad de `PRIVATE` a `PUBLIC`), **conserva su `displayOrder` actual**.
   - Para el resto de tipos (`INITIAL`, `PROGRESS`, `FINAL`, `GARANTY`, `SIGNED`), `displayOrder` es `null`.
2. **Reindexación automática**: si se elimina una imagen `PORTAFOLIO` (vía `DELETE /images/{id}`) o se cambia su tipo a otro distinto, el backend reindexa automáticamente las restantes en secuencia `1..N` sin huecos.
3. **Nuevo campo `displayOrder` y arreglos pre-ordenados**:
   - Tanto `ProjectImageResponse` como `GalleryImagePayload` incluyen ahora `displayOrder: number | null`.
   - Todas las consultas de imágenes (`GET /projects/images/{projectId}`, `POST /projects/images`, `GET /public/projectlist`, `GET /public/project/{id}`) devuelven los arreglos **ya ordenados** con las imágenes `PORTAFOLIO` primero en orden ascendente por `displayOrder`.
   - **Portada implícita**: el elemento en índice `0` (`displayOrder === 1`) es la portada del proyecto. No existe un campo separado `coverImage`.
4. **Nuevo endpoint de reordenamiento**: `PUT /projects/images/{projectId}/portfolio/order` (exclusivo para rol `EMPLOYEE` / `ADMIN`).

---

## 2. Tipos TypeScript recomendados

```ts
export type ImageType =
  | "INITIAL"
  | "PROGRESS"
  | "FINAL"
  | "PORTAFOLIO"
  | "GARANTY"
  | "SIGNED";

export type ImageVisibility = "PRIVATE" | "CLIENT" | "PUBLIC";

/** Respuesta de GET /projects/images/{projectId} y PUT /projects/images/{projectId}/portfolio/order */
export interface ProjectImageResponse {
  imageId: string;
  filename: string;
  ext: string;
  mimeType: string;
  visibility: ImageVisibility;
  /** Posición base 1 para imágenes PORTAFOLIO (1 = portada). null para otros tipos. */
  displayOrder: number | null;
}

/** Elemento de gallery[] en GET /public/projectlist y GET /public/project/{id} */
export interface GalleryImagePayload {
  id: string;
  filePath: string;
  medPath: string;
  thumbPath: string;
  size: number;
  mimeType: string;
  type: ImageType;
  visibility: ImageVisibility;
  /** Posición base 1 para imágenes PORTAFOLIO (1 = portada). null para otros tipos. */
  displayOrder: number | null;
}

/** Body de PUT /projects/images/{projectId}/portfolio/order */
export interface ReorderPortfolioImagesRequest {
  /** Lista completa y ordenada de imageId de todas las imágenes PORTAFOLIO del proyecto */
  imageIds: string[];
}
```

---

## 3. Contratos de Endpoints

### 3.1. Vincular imagen al proyecto (sin cambios en el request)

- **Endpoint:** `POST /projects/images/create`
- **Auth:** Bearer JWT (`EMPLOYEE` / `ADMIN`)
- **Request:**

```json
{
  "projectId": "8f2a4c1e-0d43-4f1c-9a58-3d1d9a2b7c01",
  "imageId": "11111111-2222-3333-4444-555555555555",
  "type": "PORTAFOLIO",
  "visibility": "PUBLIC"
}
```

- **Response:** `204 No Content`
- **Nota para el alta secuencial:** si el usuario selecciona varias imágenes en el formulario y el frontend las sube/vincula, asegúrate de hacer las llamadas a `POST /projects/images/create` de forma **secuencial (`for ... of` con `await`)** y **no en paralelo (`Promise.all`)** si deseas garantizar que el `displayOrder` inicial respete exactamente el orden en que el usuario las eligió.

---

### 3.2. Listar imágenes de portafolio del proyecto

- **Endpoint:** `GET /projects/images/{projectId}?type=PORTAFOLIO`
- **Auth:** Bearer JWT (`EMPLOYEE` / `ADMIN` ve todas; `CLIENT` participante solo ve `CLIENT` y `PUBLIC`)
- **Response (`200 OK`):** arreglo ordenado por `displayOrder ASC`.

```json
[
  {
    "imageId": "aaaa1111-2222-3333-4444-555555555555",
    "filename": "20261125_abc123",
    "ext": ".jpg",
    "mimeType": "image/jpeg",
    "visibility": "PUBLIC",
    "displayOrder": 1
  },
  {
    "imageId": "bbbb1111-2222-3333-4444-555555555555",
    "filename": "20261125_def456",
    "ext": ".jpg",
    "mimeType": "image/jpeg",
    "visibility": "PUBLIC",
    "displayOrder": 2
  }
]
```

---

### 3.3. Reordenar imágenes de portafolio (Nuevo)

- **Endpoint:** `PUT /projects/images/{projectId}/portfolio/order`
- **Auth:** Bearer JWT (`EMPLOYEE` / `ADMIN`)
- **Request:**

```json
{
  "imageIds": [
    "bbbb1111-2222-3333-4444-555555555555",
    "aaaa1111-2222-3333-4444-555555555555"
  ]
}
```

- **Response (`200 OK`):** devuelve la lista completa de imágenes `PORTAFOLIO` del proyecto ya ordenada con su nuevo `displayOrder` (`1..N`), lista para reemplazar directamente el estado en el frontend.

```json
[
  {
    "imageId": "bbbb1111-2222-3333-4444-555555555555",
    "filename": "20261125_def456",
    "ext": ".jpg",
    "mimeType": "image/jpeg",
    "visibility": "PUBLIC",
    "displayOrder": 1
  },
  {
    "imageId": "aaaa1111-2222-3333-4444-555555555555",
    "filename": "20261125_abc123",
    "ext": ".jpg",
    "mimeType": "image/jpeg",
    "visibility": "PUBLIC",
    "displayOrder": 2
  }
]
```

- **Reglas de validación y posibles errores (RFC 9457 `ProblemDetail`):**

| HTTP | `error` | Causa |
| :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | `imageIds` viene vacío o contiene elementos `null`. |
| `400` | `DATA_VALIDATION_ERROR` | Existen IDs duplicados en `imageIds`. |
| `400` | `DATA_VALIDATION_ERROR` | La lista no coincide exactamente con todas las imágenes `PORTAFOLIO` del proyecto (faltan imágenes, hay IDs de otro proyecto o de otro tipo como `INITIAL`/`FINAL`). |
| `401` | `UNAUTHORIZED` | Sin token JWT válido. |
| `403` | `FORBIDDEN` | Usuario autenticado sin rol `EMPLOYEE` / `ADMIN`. |
| `404` | `RESOURCE_NOT_FOUND` | El `projectId` no existe. |

> **Importante:** Al invocar `PUT /projects/images/{projectId}/portfolio/order`, envía siempre **todas** las imágenes `PORTAFOLIO` del proyecto (incluyendo tanto `PUBLIC` como `PRIVATE`/`CLIENT` si las hubiera), no solo las públicas.

---

### 3.4. Catálogo y detalle público (Portada automática)

- **Endpoints:**
  - `GET /public/projectlist?page=0&size=10`
  - `GET /public/project/{id}`
- **Comportamiento:** el arreglo `gallery` ya llega ordenado con las imágenes `PORTAFOLIO` al inicio en orden `displayOrder ASC`.
- **Cómo obtener la portada en el front:**

```ts
const coverImage = project.gallery[0] ?? null;
// Usar coverImage?.medPath o coverImage?.thumbPath en tarjetas del catálogo
```

> Nota: `GET /public/projectlist` solo incluye imágenes con `visibility = "PUBLIC"`. Si la imagen en `displayOrder = 1` estuviera marcada como `PRIVATE`, la portada visible en el catálogo público será la siguiente imagen `PUBLIC` con menor `displayOrder`. En el panel admin conviene advertir o resaltar si la imagen marcada como portada (`displayOrder === 1`) no tiene visibilidad `PUBLIC`.

---

## 4. Guía de ajustes en Next.js

### 4.1. Servicio / cliente API

```ts
// lib/api/project-images.ts
export async function reorderPortfolioImages(
  projectId: string,
  imageIds: string[],
  token: string
): Promise<ProjectImageResponse[]> {
  const res = await fetch(
    `${process.env.NEXT_PUBLIC_API_URL}/projects/images/${projectId}/portfolio/order`,
    {
      method: "PUT",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({ imageIds }),
    }
  );

  if (!res.ok) {
    const problem = await res.json().catch(() => null);
    throw new Error(problem?.description ?? "No se pudo actualizar el orden del portafolio");
  }

  return res.json();
}
```

### 4.2. Recomendaciones de UX en el Panel de Administración

1. **Indicador de Portada:** mostrar un badge `"Portada"` en la primera tarjeta (`index === 0` o `image.displayOrder === 1`) y opcionalmente el número de posición (`#1`, `#2`, ...).
2. **Interacción de reordenamiento:**
   - Soportar drag & drop (p. ej. `@dnd-kit/core` + `@dnd-kit/sortable`) y/o botones accesibles de **"Subir / Bajar"** o **"Establecer como portada"** (que mueve el `imageId` al índice `0` del arreglo).
   - Aplicar actualización optimista en el estado local, llamar a `PUT /projects/images/{projectId}/portfolio/order` con el nuevo `imageIds[]`, sincronizar con la respuesta `200 OK` y hacer rollback con toast de error si la petición falla.
3. **Al subir/vincular múltiples imágenes de portafolio:** ejecutar `POST /projects/images/create` secuencialmente para preservar el orden de selección y refrescar con `GET /projects/images/{projectId}?type=PORTAFOLIO`.
4. **Al eliminar una imagen (`DELETE /images/{id}`):** volver a consultar `GET /projects/images/{projectId}?type=PORTAFOLIO` (o revalidar la query) para reflejar los nuevos `displayOrder` reindexados automáticamente por el backend.
5. **Revalidación de caché en Next.js:** si el catálogo público (`/portafolio` o páginas que consumen `/public/projectlist`) usa ISR o `fetch` cacheado, revalidar la ruta/tag correspondiente tras guardar el nuevo orden.
