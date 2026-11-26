Problema principal
En la captura, la parte superior ya indica “Etapa 2 de 7 · 17% completado”, pero el usuario debe bajar bastante para ver evidencias, especificaciones y acciones. Para un cliente de carpintería, la pregunta mental es: “¿en qué va mi mueble, está bien, y cuándo lo recibo?”; esa respuesta debe ser visible sin scroll.

El GIF por estatus es una gran oportunidad visual, pero si aparece arriba con fondo blanco y ocupa mucho espacio, puede sentirse como una ilustración decorativa en vez de un indicador de progreso. Además, el blanco puede romper la continuidad con el fondo real de la página.

Reorganiza la primera pantalla
Coloca un “panel de estado” fijo o muy compacto al inicio, con esta jerarquía:

Prioridad	Elemento	Recomendación
1	Etapa actual	“Diseñando” con un indicador claro de etapa 2 de 7
2	Progreso	Barra visual, no solo “17%”; muestra 2 de 7 etapas
3	Entrega	“Entrega estimada: 27 nov 2026” destacado
4	Proyecto	Folio y nombre del mueble, secundarios
5	Acción	CTA principal: “Ver avance”, “Contactar taller” o “Activar cuenta”
La fecha de entrega estimada y el folio ya existen, pero deben elevarse visualmente: hoy parecen datos de ficha técnica, no la información que el cliente más quiere ver.

Mejora el timeline
El listado de las 7 etapas es correcto, pero puede ocupar demasiado espacio vertical. Conviértelo en un stepper horizontal compacto para escritorio y en un carrusel o timeline de dos filas para móvil:

Etapas completadas: ícono de check, color neutro o verde.

Etapa actual: resaltada con color de marca, animación sutil y etiqueta “En proceso”.

Etapas futuras: gris claro, sin animación.

Al pulsar una etapa, abre un panel lateral o modal con descripción, evidencias y fecha; no la muestres toda en la página.

Ejemplo de jerarquía visual:

INICIO ✓ → DISEÑANDO ● → MATERIALES → CORTES → ARMADO → ACABADO → LISTO

Así el usuario entiende el recorrido completo sin hacer scroll y conserva el contexto de que “Diseñando” es la etapa actual.

Integra el GIF al estado
No uses el GIF como un bloque grande independiente. Hazlo parte del componente de etapa actual:

Muestra el GIF en un contenedor pequeño, por ejemplo 96–160 px, junto al título “Diseñando”.

Usa un fondo transparente real y valida que no haya un background-color: #fff en el contenedor, tarjeta o imagen.

Si el GIF tiene movimiento, limita la animación a la etapa actual; las etapas pasadas y futuras deben ser estáticas.

Ofrece una alternativa accesible: al pasar el mouse o al enfocar, muestra una descripción textual de la etapa.

Considera prefers-reduced-motion para usuarios sensibles al movimiento.

Esto convierte el GIF en una señal de progreso, no en un elemento que empuja todo el contenido hacia abajo.

Reduce el scroll con secciones colapsables
La página actualmente muestra especificaciones, evidencia fotográfica, activación de cuenta y contacto de forma lineal. Eso genera una experiencia larga, especialmente en móvil.

Sugiero este orden:

Panel de estado y entrega — siempre visible al inicio.

Timeline de etapas — compacto.

Evidencia del taller — carrusel horizontal de 3 a 5 fotos, no una galería vertical.

Especificaciones — acordeón: “Ver especificaciones de mi mueble”.

Cuenta, garantía y contacto — una sección final compacta o botones flotantes.

Las especificaciones —madera, acabado, herrajes, medidas y estilo— son valiosas, pero rara vez son lo primero que el cliente necesita consultar durante el seguimiento.

Refuerza la confianza
La evidencia fotográfica es probablemente el contenido más persuasivo para un cliente de carpintería, porque demuestra trabajo real del taller. Dale más protagonismo visual, pero sin alargar la página:

Usa un carrusel con miniaturas y una imagen principal.

Etiqueta cada foto con etapa y fecha: “Armado · 16 nov”.

Permite ampliar la imagen en un lightbox.

Si no hay fotos de la etapa actual, muestra un estado honesto: “Fotos disponibles al iniciar armado”, en vez de dejar un vacío.

Acciones más claras
Actualmente hay dos CTAs importantes: activar cuenta y conversar por WhatsApp. Sepáralos por intención:

CTA primario: “Ver avance detallado” o “Contactar al taller”.

CTA secundario: “Activar mi cuenta de cliente”.

Acceso persistente: botón fijo de WhatsApp en móvil, pero discreto para no competir con el seguimiento.

Evita que “Activar mi Cuenta de Cliente” sea el elemento más llamativo si el usuario ya está consultando el estatus; puede desviar la atención del objetivo principal.

Cambios concretos
Implementaría primero estos cinco ajustes:

Crear un encabezado de seguimiento compacto con etapa, barra de progreso, fecha de entrega y folio.

Convertir las 7 etapas en un stepper horizontal, con la etapa actual claramente resaltada.

Reducir el GIF a un elemento lateral o integrado en la tarjeta de etapa actual, con fondo transparente verificado.

Convertir especificaciones en un acordeón y evidencias en un carrusel.

Mantener un CTA principal por pantalla y mover account/WhatsApp a una zona secundaria o fija.

Con esos cambios, el usuario debería entender el avance del proyecto en menos de cinco segundos, sin desplazarse, mientras conserva acceso a evidencias, especificaciones y contacto cuando lo necesite.